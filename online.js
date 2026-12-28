import config from './firebase-config.js';

const CDN = 'https://www.gstatic.com/firebasejs/13.4.0/firebase-';
if (config) start().catch(() => { $('who').textContent = 'Could not connect. Check your internet and reload.'; });

async function start() {
  const [{ initializeApp }, A, F] = await Promise.all(['app', 'auth', 'firestore'].map(n => import(CDN + n + '.js')));
  const app = initializeApp(config), auth = A.getAuth(app), db = F.getFirestore(app);
  let user = null, stop = null, timer = 0, busy = false;

  const say = t => { $('msg').textContent = t; };
  const userRef = () => F.doc(db, 'users', user.uid);
  const groupRef = c => F.doc(db, 'groups', c);
  const meRef = c => F.doc(db, 'groups', c, 'members', user.uid);
  const dayKey = d => d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0');

  // What friends can see: name, minutes for the last 7 days, and when the current timer ends.
  function card() {
    const days = {};
    for (let i = 0; i < 7; i++) days[dayKey(ago(i))] = sum(log.filter(e => e.d === key(ago(i))));
    const r = load('pp-run3', null);
    const until = r && r.since && !r.brk ? r.since + (r.mode === 'watch' ? 8 * 36e5 : r.total - r.done) : 0;
    return { name: (user.displayName || 'Student').slice(0, 40), days, until };
  }

  async function push() {
    if (!user) return;
    await F.setDoc(userRef(), {
      log: JSON.stringify(log), routine: JSON.stringify(routine), plan: JSON.stringify(plan),
      goal: load('pp-goal', 120), del: load('pp-del', []), group: load('pp-group', ''),
      updated: load('pp-updated', 0)
    });
    const code = load('pp-group', '');
    if (code) await F.setDoc(meRef(code), card());
  }

  window.onSave = k => {
    if (busy || !user || k === 'pp-updated') return;
    if (['pp-routine', 'pp-plan', 'pp-goal'].includes(k)) save('pp-updated', Date.now());
    clearTimeout(timer);
    timer = setTimeout(() => push().catch(() => say('Sync failed. It will retry on your next change.')), 1500);
  };

  async function pull() {
    const snap = await F.getDoc(userRef());
    busy = true;
    // A different account on the same device must not inherit the previous one's record.
    const owner = load('pp-owner', '');
    if (owner && owner !== user.uid) {
      log = []; routine = []; plan = null;
      save('pp-del', []); save('pp-group', ''); save('pp-updated', 0); save('pp-goal', 120);
    }
    save('pp-owner', user.uid);
    if (snap.exists()) {
      const r = snap.data();
      const del = new Set([...load('pp-del', []), ...(r.del || [])]);
      const all = new Map([...JSON.parse(r.log || '[]'), ...log].map(e => [e.t + '|' + e.s + '|' + e.m, e]));
      log = [...all.values()].filter(e => !del.has(e.t));
      save('pp-del', [...del]);
      if (r.updated > load('pp-updated', 0) || !load('pp-updated', 0)) {
        routine = JSON.parse(r.routine || '[]'); plan = JSON.parse(r.plan || 'null');
        save('pp-goal', r.goal || 120); save('pp-updated', r.updated || 0);
      }
      if (!load('pp-group', '')) save('pp-group', r.group || '');
    }
    save('pp-log', log); save('pp-routine', routine); save('pp-plan', plan);
    busy = false;
    stats(); plans(); routines();
    await push();
  }

  function watch() {
    stop?.(); stop = null;
    const code = load('pp-group', '');
    $('gbox').hidden = !code; $('cform').hidden = $('jform').hidden = !!code;
    if (!code) return;
    $('code').textContent = code;
    F.getDoc(groupRef(code)).then(g => { $('gtitle').textContent = g.data()?.name || 'Group'; });
    stop = F.onSnapshot(F.collection(db, 'groups', code, 'members'), snap => {
      const week = Array.from({ length: 7 }, (_, i) => dayKey(ago(i)));
      const rows = snap.docs.map(d => d.data())
        .map(m => ({ ...m, total: week.reduce((t, k) => t + (m.days?.[k] || 0), 0) }))
        .sort((a, b) => b.total - a.total);
      list('board', rows.map((m, i) => item((i + 1) + '. ' + m.name + (m.until > Date.now() ? ' (studying now)' : ''), el('b', m.total + ' min'))), 'No members yet.');
    }, () => say('Could not load the group.'));
  }

  async function join(code) {
    if (!(await F.getDoc(groupRef(code))).exists()) return say('No group has that code.');
    await F.setDoc(meRef(code), card());
    save('pp-group', code); say(''); watch();
  }

  $('cform').onsubmit = async e => {
    e.preventDefault();
    const abc = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
    const code = [...crypto.getRandomValues(new Uint8Array(8))].map(n => abc[n % 32]).join('');
    try {
      await F.setDoc(groupRef(code), { name: $('gname').value.trim(), owner: user.uid });
      await join(code);
    } catch { say('Could not create the group.'); }
  };
  $('jform').onsubmit = e => { e.preventDefault(); join($('gcode').value.trim().toUpperCase()).catch(() => say('Could not join.')); };
  $('leave').onclick = async () => {
    const code = load('pp-group', '');
    stop?.(); stop = null;
    try { await F.deleteDoc(meRef(code)); save('pp-group', ''); watch(); } catch { say('Could not leave. Try again.'); watch(); }
  };
  const failed = () => { $('who').textContent = 'Sign-in did not finish. Try again.'; };
  // Google blocks popup sign-in inside app web views, so the Android app signs in natively.
  window.nativeGoogleToken = token => A.signInWithCredential(auth, A.GoogleAuthProvider.credential(token)).catch(failed);
  $('auth').onclick = () => {
    if (user) return A.signOut(auth).catch(failed);
    if (!window.StudyZooNative) return A.signInWithPopup(auth, new A.GoogleAuthProvider()).catch(failed);
    if (!config.webClientId) { $('who').textContent = 'App sign-in is not set up yet.'; return; }
    window.StudyZooNative.signIn(config.webClientId);
  };

  $('auth').hidden = false;
  A.onAuthStateChanged(auth, async u => {
    user = u;
    $('auth').textContent = u ? 'Sign out' : 'Sign in with Google';
    $('who').textContent = u ? 'Signed in as ' + (u.displayName || u.email) : 'Sign in to sync your record and study with friends. Group members see your name, your study minutes and whether you are studying.';
    $('online').hidden = !u;
    if (!u) { stop?.(); stop = null; return; }
    try { await pull(); } catch { busy = false; say('Could not sync your record.'); }
    watch();
  });
}
