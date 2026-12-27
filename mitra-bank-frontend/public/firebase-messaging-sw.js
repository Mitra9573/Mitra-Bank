// Classic service worker: pin the compat scripts to your installed Firebase version.
importScripts('/firebase-public-config.js');
importScripts('https://www.gstatic.com/firebasejs/13.5.1/firebase-app-compat.js');
importScripts('https://www.gstatic.com/firebasejs/13.5.1/firebase-messaging-compat.js');
const pushApp = firebase.initializeApp(self.MITRA_FIREBASE_CONFIG, "mitra-push");
firebase.messaging(pushApp);
// Notification payloads are displayed automatically while the page is in the background.
// Do not also call showNotification here; that would create duplicate alerts.