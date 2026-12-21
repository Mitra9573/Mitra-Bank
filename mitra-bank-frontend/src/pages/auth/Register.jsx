import { useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { register } from '../../services/authService';
import { getErrorMessage, getFieldErrors } from '../../utils/errorHandler';
import { registrationPayload, validateRegistration, passwordValid } from '../../utils/validation';
import PasswordChecklist from '../../components/PasswordChecklist';

export default function Register() {
    const navigate = useNavigate();
    const [form, setForm] = useState({
        fullName: '', email: '', password: '', countryCode: '91', phone: '', address: ''
    });
    const [showPassword, setShowPassword] = useState(false);
    const [touched, setTouched] = useState({});
    const [serverErrors, setServerErrors] = useState({});
    const [error, setError] = useState('');
    const [loading, setLoading] = useState(false);
    const submitting = useRef(false);
    const validation = validateRegistration(form);

    function fieldError(name) {
        return serverErrors[name] || (touched[name] ? validation[name] : '') || '';
    }
    function fieldClass(name) {
        return 'form-control' + (fieldError(name) ? ' is-invalid'
            : touched[name] && form[name] && !validation[name] ? ' is-valid' : '');
    }
    function blur(name) {
        setTouched(previous => ({ ...previous, [name]: true }));
    }
    function change(event) {
        const { name, value } = event.target;
        const next = name === 'countryCode' ? value.replace(/\D/g, '').slice(0, 3)
            : name === 'phone' ? value.replace(/\D/g, '').slice(0, 14) : value;
        setForm(previous => ({ ...previous, [name]: next }));
        setServerErrors(previous => ({
            ...previous, [name]: '',
            ...(name === 'countryCode' || name === 'phone' ? { phone: '', countryCode: '' } : {})
        }));
        setError('');
    }
    function feedback(name) {
        const message = fieldError(name);
        return message ? <div className="invalid-feedback d-block" id={name + '-error'} role="alert">{message}</div> : null;
    }

    async function handleSubmit(event) {
        event.preventDefault();
        if (submitting.current) return;
        setTouched(Object.fromEntries(Object.keys(form).map(key => [key, true])));
        setServerErrors({});
        setError('');
        if (Object.keys(validation).length) return;
        submitting.current = true;
        setLoading(true);
        try {
            await register(registrationPayload(form));
            navigate('/login', {
                replace: true,
                state: { registrationSuccess: true, message: 'Registration successful. Please login.' }
            });
        } catch (err) {
            const fields = getFieldErrors(err);
            setServerErrors(fields);
            if (!Object.keys(fields).length) setError(getErrorMessage(err));
        } finally {
            submitting.current = false;
            setLoading(false);
        }
    }

    return (
        <form onSubmit={handleSubmit} noValidate>
            <h4 className="text-center mb-3">Create Customer Account</h4>
            <p className="text-secondary text-center mb-4">Register to access digital banking services</p>
            {error && <div className="alert alert-danger" role="alert">{error}</div>}

            <div className="mb-3">
                <label htmlFor="fullName" className="form-label">
                    <i className="bi bi-person me-2" aria-hidden="true" /> Full Name (as per PAN Card)
                </label>
                <input id="fullName" name="fullName" type="text" className={fieldClass('fullName')}
                    placeholder="Enter name as shown on PAN card" autoComplete="name"
                    value={form.fullName} onChange={change} onBlur={() => blur('fullName')}
                    aria-invalid={Boolean(fieldError('fullName'))} aria-describedby={fieldError('fullName') ? 'fullName-error' : undefined}
                    maxLength={100} disabled={loading} required />
                {feedback('fullName')}
            </div>

            <div className="mb-3">
                <label htmlFor="email" className="form-label">
                    <i className="bi bi-envelope me-2" aria-hidden="true" /> Email Address
                </label>
                <input id="email" name="email" type="email" className={fieldClass('email')}
                    placeholder="Enter your email address" autoComplete="email"
                    value={form.email} onChange={change} onBlur={() => blur('email')}
                    aria-invalid={Boolean(fieldError('email'))} aria-describedby={fieldError('email') ? 'email-error' : undefined}
                    maxLength={150} disabled={loading} required />
                {feedback('email')}
            </div>

            <div className="mb-3">
                <label htmlFor="password" className="form-label">
                    <i className="bi bi-lock me-2" aria-hidden="true" /> Password
                </label>
                <div className="input-group password-input-group">
                    <input id="password" name="password" type={showPassword ? 'text' : 'password'}
                        className={fieldClass('password')} placeholder="Create your password"
                        autoComplete="new-password" value={form.password} onChange={change}
                        onBlur={() => blur('password')} aria-invalid={Boolean(fieldError('password'))}
                        aria-describedby={fieldError('password') ? 'passwordHelp password-error' : 'passwordHelp'}
                        disabled={loading} required />
                    <button type="button" className="btn btn-outline-secondary password-toggle-btn"
                        aria-label={showPassword ? 'Hide password' : 'Show password'}
                        aria-controls="password" aria-pressed={showPassword}
                        onClick={() => setShowPassword(previous => !previous)} disabled={loading}>
                        <i className={showPassword ? 'bi bi-eye-slash' : 'bi bi-eye'} aria-hidden="true" />
                    </button>
                </div>

                {/* Password field error */}

                {feedback('password')}

                {/* Show checklist only when password is invalid */}

                {form.password.length > 0 &&
                    !passwordValid(form.password) && (

                        <PasswordChecklist
                            password={form.password}
                            showErrors={true}
                        />

                    )
                }
            </div>

            <div className="mb-3">
                <label htmlFor="phone" className="form-label">
                    <i className="bi bi-telephone me-2" aria-hidden="true" /> Mobile Number
                </label>
                <div className="input-group">
                    <span className="input-group-text">+</span>
                    <input id="countryCode" name="countryCode" type="tel" inputMode="numeric"
                        autoComplete="tel-country-code" aria-label="Country calling code"
                        className={fieldClass('countryCode')} style={{ flex: '0 0 68px', textAlign: 'center' }}
                        value={form.countryCode} onChange={change} onBlur={() => blur('countryCode')}
                        aria-invalid={Boolean(fieldError('countryCode'))} aria-describedby={fieldError('countryCode') ? 'countryCode-error' : undefined}
                        maxLength={3} disabled={loading} required />
                    <input id="phone" name="phone" type="tel" inputMode="numeric"
                        autoComplete="tel-national" className={fieldClass('phone')}
                        placeholder={form.countryCode === '91' ? '10-digit mobile number' : 'National phone number'}
                        value={form.phone} onChange={change} onBlur={() => blur('phone')}
                        aria-invalid={Boolean(fieldError('phone'))} aria-describedby={fieldError('phone') ? 'phone-error' : undefined}
                        maxLength={14} disabled={loading} required />
                </div>
                {feedback('countryCode')}{feedback('phone')}
                <small className="text-secondary">Include the correct country calling code.</small>
            </div>

            <div className="mb-3">
                <label htmlFor="address" className="form-label">
                    <i className="bi bi-geo-alt me-2" aria-hidden="true" /> Address
                </label>
                <textarea id="address" name="address" className={fieldClass('address')}
                    placeholder="Enter your residential address" autoComplete="street-address"
                    value={form.address} onChange={change} onBlur={() => blur('address')}
                    aria-invalid={Boolean(fieldError('address'))} aria-describedby={fieldError('address') ? 'address-error' : undefined}
                    rows={3} maxLength={250} disabled={loading} required />
                {feedback('address')}
                <small className="text-secondary">{form.address.length}/250 characters</small>
            </div>

            <button type="submit" className="btn btn-primary w-100 mt-3" disabled={loading}>
                {loading ? 'Registering...' : 'Register'}
            </button>
            <p className="text-center mt-4 mb-0">Already registered?{' '}<Link to="/login">Login</Link></p>
        </form>
    );
}