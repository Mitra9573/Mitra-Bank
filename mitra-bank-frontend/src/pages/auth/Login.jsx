import { useRef, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';

import { login } from '../../services/authService';
import { useAuth } from '../../context/AuthContext';
import { getErrorMessage } from '../../utils/errorHandler';

// Match the existing 12-digit Mitra Bank account-number format.
const ACCOUNT_NUMBER_PATTERN = /^[0-9]{12}$/;

// Client-side format check only; the backend authenticates the account.
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

function validateForm(form) {
    const errors = {};
    const identifier = form.email.trim();

    if (!identifier) {
        errors.email = 'Enter your email address or account number.';
    } else if (identifier.length > 150) {
        errors.email = 'Login identifier is too long.';
    } else if (
        !EMAIL_PATTERN.test(identifier) &&
        !ACCOUNT_NUMBER_PATTERN.test(identifier)
    ) {
        errors.email = 'Enter a valid email or a 12-digit account number.';
    }

    if (!form.password) {
        errors.password = 'Enter your password.';
    }

    return errors;
}

export default function Login() {
    const navigate = useNavigate();
    const location = useLocation();
    const { signIn } = useAuth();

    const registrationMessage = location.state?.registrationSuccess
        ? location.state.message || 'Registration successful. Please login.'
        : '';

    // Keep the existing "email" JSON key for backend compatibility.
    const [form, setForm] = useState({ email: '', password: '' });
    const [showPassword, setShowPassword] = useState(false);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState('');
    const [fieldErrors, setFieldErrors] = useState({});
    const submitting = useRef(false);

    const handleChange = event => {
        const { name, value } = event.target;
        setForm(previous => ({ ...previous, [name]: value }));
        setFieldErrors(previous => ({ ...previous, [name]: '' }));
        setError('');
    };

    const handleSubmit = async event => {
        event.preventDefault();

        if (submitting.current) return;

        setError('');
        const errors = validateForm(form);
        setFieldErrors(errors);

        if (Object.keys(errors).length > 0) return;

        submitting.current = true;
        setLoading(true);

        try {
            const identifier = form.email.trim();
            const request = {
                // Do not convert account numbers to numbers; preserve leading zeros.
                email: ACCOUNT_NUMBER_PATTERN.test(identifier)
                    ? identifier
                    : identifier.toLowerCase(),
                // Never trim a password.
                password: form.password
            };

            const response = await login(request);

            if (!response || typeof response !== 'object') {
                setError('Invalid authentication response.');
                return;
            }

            if (response.role !== 'ADMIN' && response.role !== 'CUSTOMER') {
                setError('Unsupported user role.');
                return;
            }

            if (
                typeof response.accessToken !== 'string' ||
                !response.accessToken.trim()
            ) {
                setError('Authentication token is missing.');
                return;
            }

            if (!response.customerId) {
                setError('Customer information is missing.');
                return;
            }

            signIn(response);

            navigate(
                response.role === 'ADMIN'
                    ? '/admin/dashboard'
                    : '/customer/dashboard',
                { replace: true }
            );
        } catch (err) {
            const backendErrors = err.response?.data?.fieldErrors;

            if (backendErrors && typeof backendErrors === 'object') {
                setFieldErrors({
                    email: backendErrors.email ?? backendErrors.identifier ?? '',
                    password: backendErrors.password ?? ''
                });
            }

            setError(getErrorMessage(err) || 'Unable to sign in. Please try again.');
        } finally {
            submitting.current = false;
            setLoading(false);
        }
    };

    return (
        <form onSubmit={handleSubmit} noValidate>
            <h4 className="text-center mb-3">Welcome Back</h4>

            <p className="text-secondary text-center mb-4">
                Login to access your bank account
            </p>

            {registrationMessage && (
                <div className="alert alert-success" role="status">
                    <i className="bi bi-check-circle me-2" aria-hidden="true" />
                    {registrationMessage}
                </div>
            )}

            {error && (
                <div className="alert alert-danger" role="alert">
                    <i className="bi bi-exclamation-circle me-2" aria-hidden="true" />
                    {error}
                </div>
            )}

            <div className="mb-3">
                <label htmlFor="email" className="form-label">
                    <i className="bi bi-person-vcard me-2" aria-hidden="true" />
                    Email Address or Account Number
                </label>

                <input
                    id="email"
                    type="text"
                    name="email"
                    className={`form-control${fieldErrors.email ? ' is-invalid' : ''}`}
                    placeholder="Enter email or 12-digit account number"
                    autoComplete="username"
                    autoCapitalize="none"
                    spellCheck={false}
                    maxLength={150}
                    value={form.email}
                    onChange={handleChange}
                    disabled={loading}
                    aria-invalid={Boolean(fieldErrors.email)}
                    aria-describedby={fieldErrors.email ? 'email-error' : undefined}
                    required
                />

                {fieldErrors.email && (
                    <div id="email-error" className="invalid-feedback d-block" role="alert">
                        {fieldErrors.email}
                    </div>
                )}
            </div>

            <div className="mb-3">
                <label htmlFor="password" className="form-label">
                    <i className="bi bi-lock me-2" aria-hidden="true" />
                    Password
                </label>

                <div className="input-group password-input-group">
                    <input
                        id="password"
                        type={showPassword ? 'text' : 'password'}
                        name="password"
                        className={`form-control${fieldErrors.password ? ' is-invalid' : ''}`}
                        placeholder="Enter your password"
                        autoComplete="current-password"
                        value={form.password}
                        onChange={handleChange}
                        disabled={loading}
                        aria-invalid={Boolean(fieldErrors.password)}
                        aria-describedby={fieldErrors.password ? 'password-error' : undefined}
                        required
                    />

                    <button
                        type="button"
                        className="btn btn-outline-secondary password-toggle-btn"
                        aria-label={showPassword ? 'Hide password' : 'Show password'}
                        aria-controls="password"
                        aria-pressed={showPassword}
                        onClick={() => setShowPassword(previous => !previous)}
                        disabled={loading}
                    >
                        <i
                            className={showPassword ? 'bi bi-eye-slash' : 'bi bi-eye'}
                            aria-hidden="true"
                        />
                    </button>
                </div>

                {fieldErrors.password && (
                    <div id="password-error" className="invalid-feedback d-block" role="alert">
                        {fieldErrors.password}
                    </div>
                )}
            </div>

            <div className="text-end mb-3">
                <Link to="/forgot-password" className="small text-decoration-none fw-semibold">
                    Forgot Password?
                </Link>
            </div>

            <button type="submit" className="btn btn-primary w-100 mt-2" disabled={loading}>
                {loading ? (
                    <>
                        <span className="spinner-border spinner-border-sm me-2" aria-hidden="true" />
                        Signing in...
                    </>
                ) : (
                    <>
                        <i className="bi bi-box-arrow-in-right me-2" aria-hidden="true" />
                        Login
                    </>
                )}
            </button>

            <p className="text-center mt-4 mb-0">
                New to Mitra Bank?{' '}
                <Link to="/register">Create Account</Link>
            </p>
        </form>
    );
}
