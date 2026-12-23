import { useEffect, useState } from 'react';
import api from '../api/axiosInstance';

const PATH = '/profile/email-verification';
function message(error) {
    const value = error.response?.data?.message;
    return typeof value === 'string' ? value : 'Unable to complete verification. Please try again.';
}

export default function EmailVerification({ email }) {
    const [verified, setVerified] = useState(null);
    const [otp, setOtp] = useState('');
    const [busy, setBusy] = useState(false);
    const [info, setInfo] = useState('');
    const [error, setError] = useState('');
    const [reload, setReload] = useState(0);

    useEffect(() => {
        const controller = new AbortController();
        let active = true;
        setVerified(null);
        setOtp('');
        setError('');
        setInfo('');
        api.get(PATH, { signal: controller.signal })
            .then(({ data }) => { if (active) setVerified(data.verified === true); })
            .catch(err => { if (active) setError(message(err)); });
        return () => { active = false; controller.abort(); };
    }, [email, reload]);

    async function request() {
        setBusy(true);
        setInfo('');
        setError('');
        setOtp('');
        try {
            const { data } = await api.post(PATH + '/request', null, { timeout: 30000 });
            setVerified(data.verified === true);
            setInfo(data.message);
        } catch (err) {
            setError(message(err));
        } finally { setBusy(false); }
    }

    async function confirm(event) {
        event.preventDefault();
        setBusy(true);
        setInfo('');
        setError('');
        try {
            const { data } = await api.post(PATH + '/confirm', { otp });
            setVerified(data.verified === true);
            setInfo(data.message);
            setOtp('');
        } catch (err) {
            setError(message(err));
        } finally { setBusy(false); }
    }

    return (
        <div className="profile-panel">
            <h4><i className="bi bi-envelope-check me-2" />Email verification</h4>
            <p className="text-break">{email}</p>
            {verified === true ? (
                <p className="alert alert-success">Verified — transaction email alerts are enabled.</p>
            ) : (
                <>
                    <p>Confirm your registered email to receive debit and credit alerts.</p>
                    {verified === null && !error && <p role="status">Checking verification status…</p>}
                    {verified === null && error && (
                        <button type="button" className="btn btn-outline-secondary mb-2"
                            onClick={() => setReload(n => n + 1)}>Retry status check</button>
                    )}
                    <button type="button" className="btn btn-primary mb-3"
                        onClick={request} disabled={busy || verified === null}>Send verification code</button>
                    <form onSubmit={confirm}>
                        <label htmlFor="notificationEmailOtp" className="form-label">6-digit email code</label>
                        <input id="notificationEmailOtp" className="form-control mb-2"
                            type="text" inputMode="numeric" autoComplete="one-time-code"
                            pattern="[0-9]{6}" maxLength={6} required
                            value={otp} onChange={e => setOtp(e.target.value.replace(/[^0-9]/g, '').slice(0, 6))}
                            disabled={busy || verified === null} />
                        <button type="submit" className="btn btn-success"
                            disabled={busy || verified === null || !/^[0-9]{6}$/.test(otp)}>Verify email</button>
                    </form>
                </>
            )}
            {info && <p className="alert alert-info mt-3" role="status">{info}</p>}
            {error && <p className="alert alert-danger mt-3" role="alert">{error}</p>}
        </div>
    );
}
