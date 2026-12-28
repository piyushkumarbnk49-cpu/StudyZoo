# StudyZoo

A study timer where an animal fills with water as you focus. Includes a study plan, daily routine, stats, a zoo, and optional friend groups.

## Online setup (Firebase)
1. Create a project at console.firebase.google.com and add a Web app.
2. Put its `firebaseConfig` in `firebase-config.js` as `export default {...};`
3. Authentication > Sign-in method: enable Google.
4. Create a Firestore database in production mode, paste `firestore.rules` into Rules, and publish.
5. GitHub: Settings > Pages > Deploy from a branch > main, / (root).
6. Firebase Authentication > Settings > Authorized domains: add `<your-github-username>.github.io`.
