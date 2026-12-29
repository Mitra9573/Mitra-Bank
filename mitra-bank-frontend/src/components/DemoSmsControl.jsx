import { useEffect, useRef, useState } from 'react';
import api from '../api/axiosInstance';
import { getToken } from '../api/tokenStore';
import { useAuth } from '../context/AuthContext';

function SmsEnrollment() {
    const [status, setStatus] = useState(null);
    const [consent, setConsent] = useState(false);
    const [code, setCode] = useState('');
    const [busy, setBusy] = useState(true);
    const [message, setMessage] = useState('');
    const [error, setError] = useState(false);
    const [resendAt, setResendAt] = useState(0);
    const [now, setNow] = useState(Date.now());
    const operation = useRef(0);
    const inFlight = useRef(false);

    useEffect(() => {
        // Also invalidates the first request during React StrictMode remount.
        const run = ++operation.current;
        const token = getToken();
        const current = () => run === operation.current && !!token && token === getToken();
        inFlight.current = true;
        setBusy(true);
        api.get('/demo-sms/status')
            .then(({ data }) => {
                if (current()) setStatus(data);
            })
            .catch(() => {
                if (current()) {
                    setError(true);
                    setMessage('SMS alerts are unavailable. Try refreshing.');
                }
            })
            .finally(() => {
                if (current()) {
                    inFlight.current = false;
                    setBusy(false);
                }
            });
        return () => {
            ++operation.current;
            inFlight.current = false;
        };
    }, []);

    useEffect(() => {
        if (!resendAt) return;
        const interval = window.setInterval(() => {
            const time = Date.now();
            setNow(time);
            if (time >= resendAt) window.clearInterval(interval);
        }, 1000);
        return () => window.clearInterval(interval);
    }, [resendAt]);

    async function perform(action) {
        if (inFlight.current) return;
        const token = getToken();
        if (!token) return;
        const run = ++operation.current;
        const current = () => run === operation.current && token === getToken();
        inFlight.current = true;
        setBusy(true);
        setMessage('');
        setError(false);
        try {
            if (action === 'request') {
                if (!consent) return;
                await api.post('/demo-sms/request', { consent: true });
                if (!current()) return;
                const time = Date.now();
                setResendAt(time + 60000);
                setNow(time);
                setCode('');
                setMessage('Verification requested. Enter the code sent to your registered number.');
            } else if (action === 'confirm') {
                await api.post('/demo-sms/confirm', { code });
                if (!current()) return;
                setCode('');
                setConsent(false);
                setMessage('SMS alerts enabled for future successful demo transfers.');
            } else if (action === 'disable') {
                await api.post('/demo-sms/disable', {});
                if (!current()) return;
                setCode('');
                setConsent(false);
                setMessage('SMS alerts disabled. A message already submitted to the carrier may still arrive.');
            }
            if (!current()) return;
            const { data } = await api.get('/demo-sms/status');
            if (current()) setStatus(data);
        } catch (err) {
            if (!current()) return;
            setError(true);
            const http = err.response?.status;
            if (http === 429) {
                setMessage('SMS request limit reached. Wait before retrying; the daily limit may also be reached.');
            } else if (http === 409) {
                setMessage('SMS enrollment is unavailable, already enabled, or all demo slots are in use. Refresh status.');
            } else if (http === 400 && action === 'confirm') {
                setMessage('Code incorrect, expired or attempts exhausted. Request a new code if needed.');
            } else if (http === 403) {
                setMessage('SMS enrollment unavailable or expired. Verify your email and registered mobile details.');
            } else {
                setMessage('Unable to complete the SMS operation. Refresh status before retrying.');
            }
        } finally {
            if (current()) {
                inFlight.current = false;
                setBusy(false);
            }
        }
    }

    const enabled = status?.state === 'ENABLED';
    const pending = status?.state === 'CODE_SENT';
    const seconds = Math.max(0, Math.ceil((resendAt - now) / 1000));
    return (
        <section className="border-bottom bg-light px-3 py-3 small" aria-label="SMS alerts">
            <div className="d-flex flex-wrap align-items-center gap-2">
                <strong>Debit and credit SMS</strong>
                {enabled && <span className="badge bg-success">Enabled</span>}
                {pending && <span className="badge bg-warning text-dark">Verification pending</span>}
                <button type="button" className="btn btn-sm btn-outline-secondary"
                    disabled={busy} onClick={() => perform('refresh')}>Refresh status</button>
                {(enabled || pending) && <button type="button" className="btn btn-sm btn-outline-secondary"
                    disabled={busy} onClick={() => perform('disable')}>Disable SMS</button>}
            </div>
            {status?.canRequest && !enabled && (
                <div className="mt-2">
                    <label className="d-flex align-items-start gap-2 mb-2">
                        <input type="checkbox" className="form-check-input" checked={consent}
                            disabled={busy} onChange={event => setConsent(event.target.checked)} />
                        <span>I own my registered mobile number and consent to demo debit and credit SMS.
                            Alerts include amounts and balances and may appear after sign-out or on my lock screen.</span>
                    </label>
                    <button className="btn btn-sm btn-primary" type="button"
                        disabled={busy || !consent || seconds > 0}
                        onClick={() => perform('request')}>
                        {seconds > 0 ? 'Resend in ' + seconds + 's' : pending ? 'Resend code' : 'Enable SMS alerts'}
                    </button>
                </div>
            )}
            {pending && (
                <form className="d-flex flex-wrap align-items-center gap-2 mt-2"
                    onSubmit={event => { event.preventDefault(); if (/^[0-9]{6}$/.test(code)) perform('confirm'); }}>
                    <label htmlFor="demo-sms-code">Six-digit SMS code</label>
                    <input id="demo-sms-code" className="form-control form-control-sm w-auto"
                        value={code} maxLength={6} inputMode="numeric" autoComplete="one-time-code"
                        disabled={busy} onChange={event => setCode(event.target.value.replace(/[^0-9]/g, '').slice(0, 6))} />
                    <button type="submit" disabled={busy || !/^[0-9]{6}$/.test(code)}
                        className="btn btn-sm btn-success">Verify and enable</button>
                </form>
            )}
            {status?.state === 'UNAVAILABLE' && !message && (
                <div className="mt-2 text-muted">SMS enrollment is unavailable for this account.</div>
            )}
            {enabled && <div className="mt-2 text-muted">New successful demo transfers can send SMS to your verified registered number.</div>}
            {busy && <span className="ms-2" role="status">Please wait…</span>}
            {message && <div className={error ? 'mt-2 text-danger' : 'mt-2 text-success'} role={error ? 'alert' : 'status'}>{message}</div>}
        </section>
    );
}

export default function DemoSmsControl() {
    const { user } = useAuth();
    // Remount on account switch; old challenge input and async state cannot leak.
    if (user?.role !== 'CUSTOMER' || user.customerId == null) return null;
    return <SmsEnrollment key={String(user.customerId)} />;
}
