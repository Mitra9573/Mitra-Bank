import { useState } from 'react';

import {
    Link,
    useNavigate,
    useLocation
} from 'react-router-dom';

import { login } from '../../services/authService';

import { useAuth } from '../../context/AuthContext';

import { getErrorMessage } from '../../utils/errorHandler';

// ==========================================
// MITRA BANK - LOGIN COMPONENT
// ==========================================

export default function Login() {

    const navigate = useNavigate();

    const location = useLocation();

    const { signIn } = useAuth();

    // ==========================================
    // 1. REGISTRATION SUCCESS MESSAGE
    // ==========================================

    const registrationMessage =
        location.state?.registrationSuccess
            ? location.state.message ||
              'Registration successful. Please login.'
            : '';

    // ==========================================
    // 2. FORM STATE
    // ==========================================

    const [form, setForm] = useState({

        email: '',
        password: ''

    });

    const [showPassword, setShowPassword] = useState(false);

    const [loading, setLoading] = useState(false);

    const [error, setError] = useState('');

    // ==========================================
    // 3. HANDLE INPUT CHANGES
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
    // 4. TOGGLE PASSWORD VISIBILITY
    // ==========================================

    const handleTogglePassword = () => {

        setShowPassword(previous => !previous);

    };

    // ==========================================
    // 5. HANDLE LOGIN SUBMISSION
    // ==========================================

    const handleSubmit = async event => {

        event.preventDefault();

        // Prevent repeated submission

        if (loading) return;

        setError('');

        // Validate required fields

        if (!form.email.trim() || !form.password) {

            setError('Please enter email and password.');

            return;

        }

        setLoading(true);

        try {

            // Prepare login request

            const request = {

                email: form.email.trim().toLowerCase(),

                password: form.password

            };

            // Call Spring Boot login API

            const response = await login(request);

            // Validate backend response

            if (!response || typeof response !== 'object') {

                setError('Invalid authentication response.');

                return;

            }

            // Validate supported user role

            if (
                response.role !== 'ADMIN' &&
                response.role !== 'CUSTOMER'
            ) {

                setError('Unsupported user role.');

                return;

            }

            // Validate JWT access token

            if (
                typeof response.accessToken !== 'string' ||
                !response.accessToken.trim()
            ) {

                setError('Authentication token is missing.');

                return;

            }

            // Validate customer ID

            if (!response.customerId) {

                setError('Customer information is missing.');

                return;

            }

            // Store authentication information

            signIn(response);

            // Navigate based on user role

            navigate(

                response.role === 'ADMIN'

                    ? '/admin/dashboard'

                    : '/customer/dashboard',

                { replace: true }

            );

        } catch (error) {

            setError(getErrorMessage(error));

        } finally {

            setLoading(false);

        }

    };

    // ==========================================
    // 6. LOGIN USER INTERFACE
    // ==========================================

    return (

        <form onSubmit={handleSubmit}>

            {/* Login heading */}

            <h4 className="text-center mb-3">

                Welcome Back

            </h4>

            <p className="text-secondary text-center mb-4">

                Login to access your bank account

            </p>

            {/* Registration success message */}

            {registrationMessage && (

                <div
                    className="alert alert-success"
                    role="status"
                >

                    <i className="bi bi-check-circle me-2" />

                    {registrationMessage}

                </div>

            )}

            {/* Error message */}

            {error && (

                <div
                    className="alert alert-danger"
                    role="alert"
                >

                    <i className="bi bi-exclamation-circle me-2" />

                    {error}

                </div>

            )}

            {/* Email address */}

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

                    type="email"

                    name="email"

                    className="form-control"

                    placeholder="Enter your email"

                    autoComplete="username"

                    value={form.email}

                    onChange={handleChange}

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

                        type={showPassword ? 'text' : 'password'}

                        name="password"

                        className="form-control"

                        placeholder="Enter your password"

                        autoComplete="current-password"

                        value={form.password}

                        onChange={handleChange}

                        disabled={loading}

                        required

                    />

                    {/* Password visibility button */}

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

            </div>

            {/* Login button */}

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

                        Signing in...

                    </>

                ) : (

                    <>

                        <i className="bi bi-box-arrow-in-right me-2" />

                        Login

                    </>

                )}

            </button>

            {/* Registration link */}

            <p className="text-center mt-4 mb-0">

                New to Mitra Bank?

                {' '}

                <Link to="/register">

                    Create Account

                </Link>

            </p>

        </form>

    );

}