import { initializeApp, getApps, getApp } from 'firebase/app';
import { getMessaging, isSupported } from 'firebase/messaging';

let clientPromise;

function loadPublicConfig() {
    if (globalThis.MITRA_FIREBASE_CONFIG) return Promise.resolve();
    return new Promise((resolve, reject) => {
        const script = document.createElement('script');
        script.src = '/firebase-public-config.js';
        script.onload = resolve;
        script.onerror = () => reject(new Error('Firebase configuration could not be loaded.'));
        document.head.appendChild(script);
    });
}

async function waitForActive(registration) {
    if (registration.active) return registration;
    const worker = registration.installing || registration.waiting;
    if (!worker) throw new Error('Notification service worker is not ready.');
    await new Promise((resolve, reject) => {
        const timeout = setTimeout(() => finish(new Error('Service worker did not activate.')), 15000);
        function finish(error) {
            clearTimeout(timeout);
            worker.removeEventListener('statechange', check);
            error ? reject(error) : resolve();
        }
        function check() {
            if (worker.state === 'activated') finish();
            if (worker.state === 'redundant') finish(new Error('Service worker setup failed.'));
        }
        worker.addEventListener('statechange', check);
        check();
    });
    return registration;
}

async function createClient() {
    if (!await isSupported()) throw new Error('This browser does not support Firebase web notifications.');
    await loadPublicConfig();
    const config = globalThis.MITRA_FIREBASE_CONFIG;
    const vapidKey = globalThis.MITRA_VAPID_PUBLIC_KEY;
    if (!config || !config.apiKey || config.apiKey.startsWith('PASTE_') ||
        !vapidKey || vapidKey.startsWith('PASTE_')) {
        throw new Error('Complete the public Firebase web configuration first.');
    }
    const app = getApps().some(a => a.name === 'mitra-push')
        ? getApp('mitra-push') : initializeApp(config, 'mitra-push');
    const serviceWorkerRegistration = await waitForActive(await navigator.serviceWorker.register(
        '/firebase-messaging-sw.js', { scope: '/firebase-cloud-messaging-push-scope' }
    ));
    return { app, messaging: getMessaging(app), vapidKey, serviceWorkerRegistration };
}

export function getPushClient() {
    if (!clientPromise) {
        clientPromise = createClient().catch(error => {
            clientPromise = undefined;
            throw error;
        });
    }
    return clientPromise;
}