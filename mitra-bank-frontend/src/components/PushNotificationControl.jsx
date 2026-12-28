import { useEffect, useRef, useState } from 'react';
import api from '../api/axiosInstance';
import { useAuth } from '../context/AuthContext';
import { getToken } from '../api/tokenStore';
import { connectPush, disablePush, localEnrollment, retireLocalPush } from '../services/pushNotificationService';

export default function PushNotificationControl() {
    const { user } = useAuth();
    const owner = user?.role === 'CUSTOMER' ? String(user.customerId) : null;
    const [status, setStatus] = useState('idle');
    const [message, setMessage] = useState('');
    const [alert, setAlert] = useState('');
    const [detailsBusy, setDetailsBusy] = useState(false);
    const [detailsMessage, setDetailsMessage] = useState('');
    const stopRef = useRef(null);
    const operation = useRef(0);
    const supported = typeof Notification !== 'undefined' && 'serviceWorker' in navigator;

    function stop() {
        operation.current += 1;
        stopRef.current?.();
        stopRef.current = null;
    }

    async function start() {
        stop();
        const run = operation.current;
        const token = getToken();
        const current = () => run === operation.current && token && token === getToken();
        setStatus('working');
        setMessage('Connecting notifications…');
        try {
            const cleanup = await connectPush({
                owner, current,
                onStatus: (next, text) => { if (current()) { setStatus(next); setMessage(text); } },
                onAlert: text => { if (current()) setAlert(text); }
            });
            if (current()) stopRef.current = cleanup;
            else cleanup();
        } catch (error) {
            if (current()) {
                setStatus('error');
                setMessage(error.message || 'Could not enable alerts.');
            }
        }
    }

    useEffect(() => {
        setStatus('idle'); setMessage(''); setAlert(''); setDetailsMessage('');
        if (owner && supported) {
            const existing = localEnrollment();
            if (existing && existing.owner !== owner) {
                // Account switch: remove the preceding browser subscription; no silent rebind.
                const run = ++operation.current;
                setStatus('working'); setMessage('Removing the previous browser enrollment…');
                retireLocalPush().then(() => {
                    if (run === operation.current) { setStatus('idle'); setMessage(''); }
                }).catch(() => {
                    if (run === operation.current) {
                        setStatus('error');
                        setMessage('Could not remove the previous enrollment. Turn off browser notifications and try again.');
                    }
                });
            } else if (existing?.owner === owner && Notification.permission === 'granted') {
                start();
            }
        }
        // Subscription persists on a personal device after session expiry.
        // Stop only JS listeners; a user can turn off alerts before signing out.
        return stop;
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [owner]);

    async function enable() {
        if (!supported) return;
        const permission = await Notification.requestPermission();
        if (permission !== 'granted') {
            setStatus('error');
            setMessage('Allow notifications in your browser site settings, then try again.');
            return;
        }
        await start();
    }

    async function changeDetails(enabled) {
        if (detailsBusy || !owner) return;
        const existing = localEnrollment();
        if (!existing?.fid || existing.owner !== owner) {
            setDetailsMessage('Enable mobile alerts on this browser first.');
            return;
        }
        if (enabled && !window.confirm(
            'Show transfer amounts and balances in notifications on this personal device? They may appear on your lock screen and after sign-out. Enable only on a device you control.'
        )) return;
        const run = operation.current;
        const token = getToken();
        const current = () => run === operation.current && token && token === getToken();
        setDetailsBusy(true);
        try {
            await api.post('/push/details', { fid: existing.fid, enabled }, { timeout: 10000 });
            if (current()) setDetailsMessage(enabled
                ? 'Amounts and balances enabled for new transfers on this device.'
                : 'Amounts and balances hidden for future notifications on this device.');
        } catch {
            if (current()) setDetailsMessage('Could not change notification privacy. Please try again.');
        } finally {
            setDetailsBusy(false);
        }
    }

    async function disable(allDevices = false) {
        stop();
        const run = operation.current;
        setStatus('working');
        try {
            await disablePush(owner, allDevices);
            if (run === operation.current) {
                setStatus('idle'); setMessage('Notifications disabled.'); setAlert(''); setDetailsMessage('');
            }
        } catch {
            if (run === operation.current) {
                setStatus('error');
                setMessage('Could not finish disabling notifications. Retry or block site notifications in browser settings.');
            }
        }
    }

    if (!owner) return null;
    if (!supported) return (
        <div className="alert alert-light m-2 py-2 small">This browser does not support web notifications. Email alerts still work.</div>
    );
    const busy = status === 'working' || detailsBusy;
    return (
        <section className="d-flex flex-wrap align-items-center gap-2 border-bottom bg-light px-3 py-2 small"
            aria-label="Mobile alerts">
            <strong>Mobile alerts</strong>
            {status !== 'enabled' && <button type="button" className="btn btn-sm btn-outline-primary"
                onClick={enable} disabled={busy}>Enable on this device</button>}
            <button type="button" className="btn btn-sm btn-outline-secondary"
                disabled={busy} onClick={() => disable(false)}>Turn off this device</button>
            <button type="button" className="btn btn-sm btn-outline-secondary"
                disabled={busy} onClick={() => disable(true)}>Turn off all devices</button>
            {status === 'enabled' && <>
                <button type="button" className="btn btn-sm btn-outline-primary"
                    disabled={busy} onClick={() => changeDetails(true)}>Show amounts and balances</button>
                <button type="button" className="btn btn-sm btn-outline-secondary"
                    disabled={busy} onClick={() => changeDetails(false)}>Hide amounts and balances</button>
            </>}
            {detailsMessage && <span role="status">{detailsMessage}</span>}
            <span className="text-muted">Personal devices only. Alerts may arrive after sign-out; turn them off on shared devices.</span>
            {message && <span role="status" className={status === 'error' ? 'text-danger' : 'text-success'}>{message}</span>}
            {alert && <span role="status">{alert}</span>}
        </section>
    );
}
