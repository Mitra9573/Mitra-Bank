import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { resetPassword, getResetError } from '../../services/passwordResetService';
import { clearToken } from '../../api/tokenStore';
import { getFieldErrors } from '../../utils/errorHandler';
import { passwordValid } from '../../utils/validation';
import PasswordChecklist from '../../components/PasswordChecklist';

export default function ResetPassword({ resetAuthorization = '', onRestart } = {}) {
    // Supports an already-issued legacy reset link during rollout.
    const [token, setToken] = useState(() => resetAuthorization ||
        new URLSearchParams(window.location.hash.slice(1)).get('token') || '');
    const [password, setPassword] = useState('');
    const [confirmPassword, setConfirmPassword] = useState('');
    const [showPassword, setShowPassword] = useState(false);
    const [error, setError] = useState('');
    const [fieldErrors, setFieldErrors] = useState({});
    const [loading, setLoading] = useState(false);
    const [success, setSuccess] = useState(false);
    const busy = useRef(false);

    useEffect(() => {
        if (window.location.hash) window.history.replaceState(window.history.state, '',
            window.location.pathname + window.location.search);
    }, []);

    const valid = passwordValid(password);
    const matches = Boolean(password) && password === confirmPassword;
    const tokenValid = /^[A-Za-z0-9_-]{43}$/.test(token);

    async function handleSubmit(event) {
        event.preventDefault();
        if (busy.current || !tokenValid) return;
        if (!valid || !matches) { setError('Complete all password requirements and confirm your password.'); return; }
        busy.current = true; setLoading(true); setError(''); setFieldErrors({});
        try {
            await resetPassword(token, password, confirmPassword);
            setPassword(''); setConfirmPassword(''); setToken(''); setSuccess(true);
            clearToken();
            window.dispatchEvent(new Event('bank:session-expired'));
        } catch (err) {
            const fields = getFieldErrors(err);
            setFieldErrors(fields);
            if (!Object.keys(fields).length) setError(getResetError(err));
        } finally { busy.current = false; setLoading(false); }
    }

    const restartButton = onRestart
        ? <button type="button" className="btn btn-link" onClick={onRestart} disabled={loading}>Request a new OTP</button>
        : <Link to="/forgot-password">Request a new OTP</Link>;

    if (success) return (
        <section>
            <h4 className="text-center mb-4">Password Changed</h4>
            <div className="alert alert-success" role="status">Your password has been updated. Please log in again.</div>
            <Link className="btn btn-primary w-100" to="/login">Go to Login</Link>
        </section>
    );

    if (!tokenValid) return (
        <section>
            <h4 className="text-center mb-4">Reset Password</h4>
            <div className="alert alert-warning">Reset authorization is missing or invalid.</div>
            {restartButton}
        </section>
    );

    return (
        <form onSubmit={handleSubmit} noValidate>
            <h4 className="text-center mb-3">Create a New Password</h4>
            {error && <div className="alert alert-danger" role="alert">{error}</div>}
            {fieldErrors.token && <div className="alert alert-danger" role="alert">{fieldErrors.token}</div>}
            <label htmlFor="newPassword" className="form-label">New Password</label>
            <div className="input-group">
                <input id="newPassword" type={showPassword ? 'text' : 'password'} autoComplete="new-password"
                    value={password} onChange={event => { setPassword(event.target.value); setError(''); setFieldErrors({}); }}
                    className={'form-control' + (fieldErrors.newPassword ? ' is-invalid' : '')}
                    aria-describedby="resetPasswordHelp" required disabled={loading}/>
                <button type="button" className="btn btn-outline-secondary"
                    aria-label={showPassword ? 'Hide password' : 'Show password'}
                    onClick={() => setShowPassword(previous => !previous)} disabled={loading}>
                    <i className={showPassword ? 'bi bi-eye-slash' : 'bi bi-eye'} aria-hidden="true"/>
                </button>
            </div>
            {fieldErrors.newPassword && <div className="invalid-feedback d-block" role="alert">{fieldErrors.newPassword}</div>}
            <PasswordChecklist password={password} id="resetPasswordHelp"/>
            <label htmlFor="confirmPassword" className="form-label mt-3">Confirm Password</label>
            <input id="confirmPassword" type={showPassword ? 'text' : 'password'} autoComplete="new-password"
                className={'form-control' + (fieldErrors.confirmPassword || (confirmPassword && !matches) ? ' is-invalid' : '')}
                value={confirmPassword} onChange={event => { setConfirmPassword(event.target.value); setError(''); setFieldErrors({}); }}
                required disabled={loading}/>
            {fieldErrors.confirmPassword ? <small role="alert" className="text-danger">{fieldErrors.confirmPassword}</small>
                : confirmPassword && <small className={matches ? 'text-success' : 'text-danger'}>{matches ? 'Passwords match' : 'Passwords do not match'}</small>}
            <button type="submit" className="btn btn-primary w-100 mt-3" disabled={loading || !valid || !matches}>
                {loading ? 'Updating password...' : 'Reset Password'}
            </button>
            <p className="text-center mt-3">{restartButton}</p>
        </form>
    );
}
