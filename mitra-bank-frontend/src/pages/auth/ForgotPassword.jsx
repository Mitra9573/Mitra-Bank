import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { requestPasswordReset, verifyOtp, getResetError } from '../../services/passwordResetService';
import ResetPassword from './ResetPassword';
import { EMAIL_PATTERN } from '../../utils/validation';

export default function ForgotPassword() {
    const [email, setEmail] = useState('');
    const [otp, setOtp] = useState('');
    const [step, setStep] = useState('email');
    const [resetAuthorization, setResetAuthorization] = useState('');
    const [error, setError] = useState('');
    const [loading, setLoading] = useState(false);
    const [cooldownUntil, setCooldownUntil] = useState(0);
    const [seconds, setSeconds] = useState(0);
    const busy = useRef(false);

    useEffect(() => {
        const tick = () => setSeconds(Math.max(0, Math.ceil((cooldownUntil - Date.now()) / 1000)));
        tick();
        if (cooldownUntil <= Date.now()) return;
        const timer = setInterval(tick, 1000);
        return () => clearInterval(timer);
    }, [cooldownUntil]);

    async function sendOtp(event) {
        event?.preventDefault();
        if (busy.current || (step === 'otp' && seconds > 0)) return;
        const address = email.trim().toLowerCase();
        if (!EMAIL_PATTERN.test(address) || address.length > 150) {
            setError('Enter a valid registered email.'); return;
        }
        busy.current = true; setLoading(true); setError('');
        try {
            await requestPasswordReset(address);
            setEmail(address); setOtp(''); setStep('otp');
            setCooldownUntil(Date.now() + 60_000);
        } catch (err) { setError(getResetError(err)); }
        finally { busy.current = false; setLoading(false); }
    }

    async function handleVerify(event) {
        event.preventDefault();
        if (busy.current) return;
        if (!/^[0-9]{6}$/.test(otp)) { setError('Enter the six-digit OTP.'); return; }
        busy.current = true; setLoading(true); setError('');
        try {
            const result = await verifyOtp(email, otp);
            if (!/^[A-Za-z0-9_-]{43}$/.test(result?.resetToken ?? '')) {
                setError('Unable to authorize a password reset. Request another OTP.'); return;
            }
            // Reset authorization stays in component memory, not URL or browser storage.
            setResetAuthorization(result.resetToken); setOtp(''); setStep('reset');
        } catch (err) { setError(getResetError(err)); }
        finally { busy.current = false; setLoading(false); }
    }

    function restart() {
        setResetAuthorization(''); setStep('email'); setOtp('');
        setError(''); setCooldownUntil(0);
    }

    if (step === 'reset') return <ResetPassword resetAuthorization={resetAuthorization} onRestart={restart} />;

    return (
        <section>
            <h4 className="text-center mb-3">{step === 'email' ? 'Forgot Password?' : 'Verify OTP'}</h4>
            <p className="text-secondary text-center mb-4">
                {step === 'email' ? 'Enter your registered email to request a code.'
                    : 'If your account is eligible, a six-digit code will arrive by email. It expires after five minutes.'}
            </p>
            {error && <div className="alert alert-danger" role="alert">{error}</div>}
            {step === 'email' ? (
                <form onSubmit={sendOtp} noValidate>
                    <label htmlFor="resetEmail" className="form-label">Registered Email Address</label>
                    <input id="resetEmail" type="email" className="form-control mb-3"
                        autoComplete="email" maxLength={150} value={email}
                        onChange={event => { setEmail(event.target.value); setError(''); }}
                        required disabled={loading}/>
                    <button type="submit" className="btn btn-primary w-100" disabled={loading}>
                        {loading ? 'Sending request...' : 'Send OTP'}
                    </button>
                </form>
            ) : (
                <form onSubmit={handleVerify} noValidate>
                    <label htmlFor="otp" className="form-label">Six-digit OTP</label>
                    <input id="otp" className="form-control mb-3" type="text" inputMode="numeric"
                        autoComplete="one-time-code" maxLength={6} value={otp}
                        onChange={event => { setOtp(event.target.value.replace(/\D/g,'').slice(0,6)); setError(''); }}
                        required disabled={loading} />
                    <button type="submit" className="btn btn-primary w-100" disabled={loading || otp.length !== 6}>
                        {loading ? 'Please wait...' : 'Verify OTP'}
                    </button>
                    <button type="button" className="btn btn-outline-secondary w-100 mt-2"
                        onClick={sendOtp} disabled={loading || seconds > 0}>
                        {seconds > 0 ? `Resend OTP in ${seconds}s` : 'Resend OTP'}
                    </button>
                    <button type="button" className="btn btn-link w-100" disabled={loading} onClick={restart}>Use another email</button>
                </form>
            )}
            <p className="text-center mt-4 mb-0"><Link to="/login">Back to Login</Link></p>
        </section>
    );
}
