
import { useState } from 'react';

import {
    Link,
    useNavigate
} from 'react-router-dom';

import { register } from '../../services/authService';

import { getErrorMessage } from '../../utils/errorHandler';

// ==========================================
// MITRA BANK - CUSTOMER REGISTRATION
// ==========================================

export default function Register() {

    const navigate = useNavigate();

    // ==========================================
    // 1. FORM STATE
    // ==========================================

    const [form, setForm] = useState({

        fullName: '',
        email: '',
        password: '',
        phone: '',
        address: ''

    });

    const [showPassword, setShowPassword] =
        useState(false);

    const [error, setError] = useState('');

    const [loading, setLoading] = useState(false);

    // ==========================================
    // 2. HANDLE INPUT CHANGES
    // ==========================================

    const handleChange = event => {

        const { name, value } = event.target;

        setForm(previous => ({

            ...previous,

            [name]: value

        }));

        setError('');
    };

    // ==========================================
    // 3. HANDLE PHONE NUMBER
    // ==========================================

    const handlePhoneChange = event => {

        const phone = event.target.value
            .replace(/\D/g, '')
            .slice(0, 10);

        setForm(previous => ({

            ...previous,

            phone

        }));

        setError('');
    };

    // ==========================================
    // 4. PASSWORD VISIBILITY
    // ==========================================

    const handleTogglePassword = () => {

        setShowPassword(previous => !previous);
    };

    // ==========================================
    // 5. FORM VALIDATION
    // ==========================================

    const validateForm = () => {

        if (!form.fullName.trim()) {

            return 'Please enter your full name.';
        }

        if (!form.email.trim()) {

            return 'Please enter your email address.';
        }

        const emailPattern =
            /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

        if (!emailPattern.test(form.email.trim())) {

            return 'Please enter a valid email address.';
        }

        if (!form.password) {

            return 'Please enter your password.';
        }

        if (form.password.length < 8) {

            return 'Password must contain at least 8 characters.';
        }

        if (
            new TextEncoder()
                .encode(form.password).length > 72
        ) {

            return 'Password exceeds the supported length.';
        }

        const phonePattern = /^[0-9]{10}$/;

        if (!phonePattern.test(form.phone.trim())) {

            return 'Please enter a valid 10-digit phone number.';
        }

        if (!form.address.trim()) {

            return 'Please enter your address.';
        }

        return '';
    };

    // ==========================================
    // 6. HANDLE REGISTRATION
    // ==========================================

    const handleSubmit = async event => {

        event.preventDefault();

        if (loading) return;

        setError('');

        const validationError = validateForm();

        if (validationError) {

            setError(validationError);

            return;
        }

        setLoading(true);

        try {

            const request = {

                fullName: form.fullName.trim(),

                email: form.email
                    .trim()
                    .toLowerCase(),

                password: form.password,

                phone: form.phone.trim(),

                address: form.address.trim()

            };

            // Call Spring Boot registration API

            await register(request);

            // Redirect to login page

            navigate('/login', {

                replace: true,

                state: {

                    registrationSuccess: true,

                    message:
                        'Registration successful. Please login.'

                }

            });

        } catch (error) {

            setError(getErrorMessage(error));

        } finally {

            setLoading(false);
        }
    };

    // ==========================================
    // 7. REGISTRATION USER INTERFACE
    // ==========================================

    return (

        <form onSubmit={handleSubmit}>

            {/* Registration Heading */}

            <h4 className="text-center mb-3">

                Create Customer Account

            </h4>

            <p className="text-secondary text-center mb-4">

                Register to access digital banking services

            </p>

            {/* Error Message */}

            {error && (

                <div
                    className="alert alert-danger"
                    role="alert"
                >

                    <i className="bi bi-exclamation-circle me-2" />

                    {error}

                </div>
            )}

            {/* Full Name */}

            <div className="mb-3">

                <label
                    htmlFor="fullName"
                    className="form-label"
                >

                    <i className="bi bi-person me-2" />

                    Full Name

                </label>

                <input
                    id="fullName"
                    name="fullName"
                    type="text"
                    className="form-control"
                    placeholder="Enter your full name"
                    autoComplete="name"
                    value={form.fullName}
                    onChange={handleChange}
                    maxLength={100}
                    disabled={loading}
                    required
                />

            </div>

            {/* Email Address */}

            <div className="mb-3">

                <label
                    htmlFor="email"
                    className="form-label"
                >

                    <i className="bi bi-envelope me-2" />

                    Email Address

                </label>

                <input
                    id="email"
                    name="email"
                    type="email"
                    className="form-control"
                    placeholder="Enter your email address"
                    autoComplete="email"
                    value={form.email}
                    onChange={handleChange}
                    maxLength={150}
                    disabled={loading}
                    required
                />

            </div>

            {/* Password */}

            <div className="mb-3">

                <label
                    htmlFor="password"
                    className="form-label"
                >

                    <i className="bi bi-lock me-2" />

                    Password

                </label>

                <div className="input-group password-input-group">

                    <input
                        id="password"
                        name="password"
                        type={
                            showPassword
                                ? 'text'
                                : 'password'
                        }
                        className="form-control"
                        placeholder="Create your password"
                        autoComplete="new-password"
                        value={form.password}
                        onChange={handleChange}
                        minLength={8}
                        aria-describedby="passwordHelp"
                        disabled={loading}
                        required
                    />

                    {/* Show / Hide Password */}

                    <button
                        type="button"
                        className="btn btn-outline-secondary password-toggle-btn"
                        aria-label={
                            showPassword
                                ? 'Hide password'
                                : 'Show password'
                        }
                        aria-controls="password"
                        onClick={handleTogglePassword}
                        disabled={loading}
                    >

                        <i
                            className={
                                showPassword
                                    ? 'bi bi-eye-slash'
                                    : 'bi bi-eye'
                            }
                            aria-hidden="true"
                        />

                    </button>

                </div>

                <small
                    id="passwordHelp"
                    className="text-secondary"
                >

                    Password must contain at least 8 characters.

                </small>

            </div>

            {/* ====================================== */}
            {/* PHONE NUMBER WITH COUNTRY CODE +91    */}
            {/* ====================================== */}

            <div className="mb-3">

                <label
                    htmlFor="phone"
                    className="form-label"
                >

                    <i className="bi bi-telephone me-2" />

                    Mobile Number

                </label>

                <div className="input-group">

                    {/* Indian Country Code */}

                    <span
                        className="input-group-text"
                        style={{
                            backgroundColor: '#173b59',
                            color: '#ffffff',
                            fontWeight: '600'
                        }}
                    >

                        🇮🇳 +91

                    </span>

                    <input
                        id="phone"
                        name="phone"
                        type="tel"
                        inputMode="numeric"
                        className="form-control"
                        placeholder="Enter 10-digit mobile number"
                        autoComplete="tel-national"
                        value={form.phone}
                        onChange={handlePhoneChange}
                        maxLength={10}
                        pattern="[0-9]{10}"
                        disabled={loading}
                        required
                    />

                </div>

                {/* Mobile Number Validation */}

                {form.phone.length > 0 && (

                    <small
                        className={
                            form.phone.length === 10
                                ? 'text-success'
                                : 'text-danger'
                        }
                    >

                        {form.phone.length === 10
                            ? '✓ Valid mobile number'
                            : 'Enter a valid 10-digit mobile number'}

                    </small>
                )}

            </div>

            {/* Address */}

            <div className="mb-3">

                <label
                    htmlFor="address"
                    className="form-label"
                >

                    <i className="bi bi-geo-alt me-2" />

                    Address

                </label>

                <textarea
                    id="address"
                    name="address"
                    className="form-control"
                    placeholder="Enter your residential address"
                    autoComplete="street-address"
                    value={form.address}
                    onChange={handleChange}
                    rows={3}
                    disabled={loading}
                    required
                />

            </div>

            {/* Registration Button */}

            <button
                type="submit"
                className="btn btn-primary w-100 mt-3"
                disabled={loading}
            >

                {loading ? (

                    <>

                        <span
                            className="spinner-border spinner-border-sm me-2"
                            aria-hidden="true"
                        />

                        Registering...

                    </>

                ) : (

                    <>

                        <i className="bi bi-person-plus me-2" />

                        Register

                    </>

                )}

            </button>

            {/* Login Link */}

            <p className="text-center mt-4 mb-0">

                Already registered?

                {' '}

                <Link to="/login">

                    Login

                </Link>

            </p>

        </form>

    );
}
