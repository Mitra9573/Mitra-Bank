import {
    register,
    unregister,
    onRegistered,
    onMessage
} from 'firebase/messaging';

import {
    getInstallations,
    deleteInstallations
} from 'firebase/installations';

import api from '../api/axiosInstance';
import { getPushClient } from '../config/firebase';

const STORAGE = 'mitra:push-enrollment:v1';

export function localEnrollment() {
    try {
        return JSON.parse(localStorage.getItem(STORAGE)) || null;
    } catch {
        return null;
    }
}

const saveEnrollment = (owner, fid) =>
    localStorage.setItem(
        STORAGE,
        JSON.stringify({ owner, fid })
    );

// Retire a previous browser installation before switching
// customer identities.
// A FID can never be silently reassigned by the server.

export async function retireLocalPush() {

    const { app, messaging } = await getPushClient();

    await unregister(messaging);

    await deleteInstallations(getInstallations(app));

    localStorage.removeItem(STORAGE);
}

export async function connectPush({
    owner,
    current,
    onStatus,
    onAlert
}) {

    const client = await getPushClient();

    if (!current()) return () => {};

    const previous = localEnrollment();

    if (previous && previous.owner !== owner) {

        await retireLocalPush();

        if (!current()) return () => {};
    }

    let stopped = false;
    let timer;

    const live = () => !stopped && current();

    const cleanup = () => {

        stopped = true;

        clearTimeout(timer);

        stopRegistration();

        stopMessages();
    };

    // Firebase registration listener

    const stopRegistration = onRegistered(
        client.messaging,
        async fid => {

            if (!live()) return;

            clearTimeout(timer);

            try {

                const old = localEnrollment();

                await api.post(
                    '/push/register',
                    { fid },
                    { timeout: 15000 }
                );

                if (!live()) return;

                saveEnrollment(owner, fid);

                if (
                    old?.owner === owner &&
                    old.fid &&
                    old.fid !== fid
                ) {

                    // A rotated installation must no longer
                    // be targeted.

                    try {

                        await api.post(
                            '/push/unregister',
                            { fid: old.fid },
                            { timeout: 10000 }
                        );

                    } catch {

                        // FCM UNREGISTERED cleanup and expiry
                        // also retire stale records.
                    }
                }

                if (live()) {

                    onStatus(
                        'enabled',
                        'Mobile alerts are enabled on this browser.'
                    );
                }

            } catch (error) {

                if (live()) {

                    onStatus(
                        'error',
                        error.response?.status === 409
                            ? 'Device limit or existing enrollment. Disable this browser or all devices, then try again.'
                            : 'Could not enroll this browser. Check Firebase and backend settings.'
                    );
                }
            }
        }
    );

    // UPDATED: Foreground notification listener

    const stopMessages = onMessage(
        client.messaging,
        payload => {

            if (!live()) return;

            const title =
                payload.notification?.title ||
                'Mitra Bank';

            const body =
                payload.notification?.body ||
                'Mitra Bank: an account update is available.';

            // Display in-app alert

            onAlert(body);

            // Display system notification when the
            // application is open and visible

            if (
                typeof Notification !== 'undefined' &&
                Notification.permission === 'granted' &&
                document.visibilityState === 'visible'
            ) {

                client.serviceWorkerRegistration
                    .showNotification(title, {

                        body: body,

                        tag: payload.messageId || undefined

                    })
                    .catch(error => {

                        console.error(
                            'Notification display failed:',
                            error
                        );
                    });
            }
        }
    );

    // Registration timeout

    timer = setTimeout(() => {

        if (live()) {

            onStatus(
                'error',
                'Firebase registration is taking too long. Try again.'
            );
        }

        cleanup();

    }, 30000);

    try {

        await register(client.messaging, {

            vapidKey: client.vapidKey,

            serviceWorkerRegistration:
                client.serviceWorkerRegistration
        });

        return cleanup;

    } catch (error) {

        cleanup();

        throw error;
    }
}

// Disable push notifications

export async function disablePush(
    owner,
    allDevices = false
) {

    const previous = localEnrollment();

    // Revoke server-side authorization before
    // removing the local subscription.

    if (allDevices) {

        await api.post(
            '/push/unregister-all',
            {},
            { timeout: 15000 }
        );

    } else if (
        previous?.owner === owner &&
        previous.fid
    ) {

        await api.post(
            '/push/unregister',
            { fid: previous.fid },
            { timeout: 15000 }
        );
    }

    // Always retire the local FID.
    // Handles a shared browser or partial enrollment.

    await retireLocalPush();
}