import { useEffect, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';

import {
    register,
    requestRegistrationOtp
} from '../../services/authService';

import {
    getErrorMessage,
    getFieldErrors
} from '../../utils/errorHandler';

import {
    registrationPayload,
    validateRegistration,
    passwordValid
} from '../../utils/validation';

import PasswordChecklist from '../../components/PasswordChecklist';

export default function Register() {

    const navigate = useNavigate();

    // Registration form state
    const [form, setForm] = useState({
        fullName: '',
        email: '',
        password: '',
        countryCode: '91',
        phone: '',
        address: ''
    });

    const [showPassword, setShowPassword] = useState(false);
    const [touched, setTouched] = useState({});
    const [serverErrors, setServerErrors] = useState({});
    const [error, setError] = useState('');
    const [loading, setLoading] = useState(false);

    // OTP state variables
    const [otp, setOtp] = useState('');
    const [phoneOtp, setPhoneOtp] = useState('');
    const [otpInfo, setOtpInfo] = useState(null);
    const [sendingOtp, setSendingOtp] = useState(false);
    const [otpMessage, setOtpMessage] = useState('');
    const [clock, setClock] = useState(Date.now());

    // Prevent duplicate requests
    const submitting = useRef(false);
    const requestingOtp = useRef(false);

    // Registration validation
    const validation = validateRegistration(form);

    // OTP resend countdown
    const resendSeconds = otpInfo
        ? Math.max(
            0,
            Math.ceil((otpInfo.resendAt - clock) / 1000)
        )
        : 0;

    // OTP expiry countdown
    const expirySeconds = otpInfo
        ? Math.max(
            0,
            Math.ceil((otpInfo.expiresAt - clock) / 1000)
        )
        : 0;

    // Update OTP countdown every second
    useEffect(() => {

        if (!otpInfo) return;

        const timer = setInterval(() => {
            setClock(Date.now());
        }, 1000);

        return () => clearInterval(timer);

    }, [otpInfo]);

    // Get field validation error
    function fieldError(name) {

        return serverErrors[name] ||
            (touched[name] ? validation[name] : '') ||
            '';
    }

    // Apply Bootstrap validation classes
    function fieldClass(name) {

        return 'form-control' + (
            fieldError(name)
                ? ' is-invalid'
                : touched[name] &&
                    form[name] &&
                    !validation[name]
                    ? ' is-valid'
                    : ''
        );
    }

    // Mark field as touched
    function blur(name) {

        setTouched(previous => ({
            ...previous,
            [name]: true
        }));
    }

    // Handle registration input changes
    function change(event) {

        const { name, value } = event.target;

        // A dual challenge belongs to the exact email and international phone.
        const contactChanged = name === 'email' ||
            ((name === 'phone' || name === 'countryCode') && otpInfo?.phoneOtpRequired);
        if (contactChanged) {
            setPhoneOtp('');

            setOtp('');
            setOtpInfo(null);
            setOtpMessage('');
        }

        const next = name === 'countryCode'
            ? value.replace(/\D/g, '').slice(0, 3)
            : name === 'phone'
                ? value.replace(/\D/g, '').slice(0, 14)
                : value;

        setForm(previous => ({
            ...previous,
            [name]: next
        }));

        setServerErrors(previous => ({
            ...previous,
            [name]: '',

            ...(contactChanged
                ? { otp: '', phoneOtp: '', challengeId: '' }
                : {}),

            ...(name === 'countryCode' || name === 'phone'
                ? { phone: '', countryCode: '' }
                : {})
        }));

        setError('');
    }

    // Display field validation feedback
    function feedback(name) {

        const message = fieldError(name);

        return message ? (

            <div
                className="invalid-feedback d-block"
                id={name + '-error'}
                role="alert"
            >
                {message}
            </div>

        ) : null;
    }

    // Send registration OTP
    async function handleSendOtp() {

        // Prevent duplicate OTP requests
        if (
            requestingOtp.current ||
            submitting.current ||
            resendSeconds > 0
        ) {
            return;
        }

        setError('');
        setOtpMessage('');

        setTouched(previous => ({
            ...previous,
            email: true,
            countryCode: true,
            phone: true
        }));

        // Validate email before sending OTP
        if (!form.email.trim() || validation.email) {

            setError('Please enter a valid email address.');
            return;
        }

        // Collect valid mobile first, even when the server feature is disabled.
        // The server response decides whether mobile OTP is required.
        if (validation.phone || validation.countryCode) {
            setError('Enter your complete mobile number with country code.');
            return;
        }
        const email = form.email.trim().toLowerCase();
        const phone = registrationPayload(form).phone;

        requestingOtp.current = true;
        setSendingOtp(true);

        try {

            const requestedAt = Date.now();
            const response = await requestRegistrationOtp(email, phone);

            if (!response.challengeId) {

                throw new Error('Invalid OTP response.');
            }

            const now = Date.now();

            setClock(now);

            // Store OTP challenge information
            setOtpInfo({
                challengeId: response.challengeId,
                email: email,
                phone,
                phoneOtpRequired: response.phoneOtpRequired === true,

                expiresAt:
                    requestedAt + response.expiresInSeconds * 1000,

                resendAt:
                    now + response.resendAfterSeconds * 1000
            });

            // Clear both previously entered OTPs
            setOtp('');
            setPhoneOtp('');

            setServerErrors(previous => ({
                ...previous,
                email: '',
                otp: '',
                phoneOtp: '',
                challengeId: ''
            }));

            // Display OTP provider response message
            setOtpMessage(
                response.message ||
                'Check your email inbox and spam folder.'
            );

        } catch (err) {

            const fields = getFieldErrors(err);
            setServerErrors(fields);
            setError(getErrorMessage(err));

        } finally {

            requestingOtp.current = false;
            setSendingOtp(false);
        }
    }

    // Verify OTP and complete registration
    async function handleSubmit(event) {

        event.preventDefault();

        // Prevent duplicate registration requests
        if (submitting.current || requestingOtp.current) {

            return;
        }

        // Mark all registration fields as touched
        setTouched(
            Object.fromEntries(
                Object.keys(form).map(key => [key, true])
            )
        );

        setServerErrors({});
        setError('');

        // Validate registration fields
        if (Object.keys(validation).length) {

            setError('Please correct the highlighted fields.');
            return;
        }

        // Check whether OTP has been requested
        if (!otpInfo?.challengeId) {

            setError('Please request an email verification code.');
            return;
        }

        // Verify OTP belongs to current email address
        if (
            otpInfo.email !==
            form.email.trim().toLowerCase()
        ) {

            setError('Please request an OTP for your current email.');
            return;
        }

        // Check OTP expiration
        if (Date.now() >= otpInfo.expiresAt) {

            setError('Your OTP has expired. Please request a new OTP.');
            return;
        }

        // Validate six-digit OTP
        if (!/^\d{6}$/.test(otp)) {

            setError('Please enter a valid 6-digit OTP.');
            return;
        }

        if (otpInfo.phoneOtpRequired) {
            if (registrationPayload(form).phone !== otpInfo.phone) {
                setError('Please request new verification codes for your current mobile number.');
                return;
            }
            if (!/^\d{6}$/.test(phoneOtp)) {
                setError('Please enter the valid 6-digit mobile OTP.');
                return;
            }
        }

        submitting.current = true;
        setLoading(true);

        try {

            // Prepare registration completion request
            const requestBody = {

                challengeId: otpInfo.challengeId,

                otp: otp,
                ...(otpInfo.phoneOtpRequired ? { phoneOtp } : {}),

                registration: {
                    ...registrationPayload(form),
                    email: otpInfo.email
                }
            };

            // Verify OTP and register customer
            await register(requestBody);

            // Clear OTP state after successful registration
            setOtp('');
            setPhoneOtp('');
            setOtpInfo(null);
            setOtpMessage('');

            // Redirect to login page
            navigate('/login', {
                replace: true,
                state: {
                    registrationSuccess: true,
                    message: 'Registration successful. Please login.'
                }
            });

        } catch (err) {

            const fields = getFieldErrors(err);

            // Normalize nested backend validation errors
            const normalizedFields = Object.fromEntries(
                Object.entries(fields).map(([name, message]) => [
                    name.replace(/^registration\./, ''),
                    message
                ])
            );

            setServerErrors(normalizedFields);
            setError(getErrorMessage(err));

        } finally {

            submitting.current = false;
            setLoading(false);
        }
    }

    return (

        <form onSubmit={handleSubmit} noValidate>

            <h4 className="text-center mb-3">
                Create Customer Account
            </h4>

            <p className="text-secondary text-center mb-4">
                Register to access digital banking services
            </p>

            {/* Global error message */}

            {error && (

                <div
                    className="alert alert-danger"
                    role="alert"
                >
                    {error}
                </div>

            )}

            {/* Full Name */}

            <div className="mb-3">

                <label
                    htmlFor="fullName"
                    className="form-label"
                >
                    <i
                        className="bi bi-person me-2"
                        aria-hidden="true"
                    />
                    Full Name (as per PAN Card)
                </label>

                <input
                    id="fullName"
                    name="fullName"
                    type="text"
                    className={fieldClass('fullName')}
                    placeholder="Enter name as shown on PAN card"
                    autoComplete="name"
                    value={form.fullName}
                    onChange={change}
                    onBlur={() => blur('fullName')}
                    aria-invalid={Boolean(fieldError('fullName'))}
                    aria-describedby={
                        fieldError('fullName')
                            ? 'fullName-error'
                            : undefined
                    }
                    maxLength={100}
                    disabled={loading}
                    required
                />

                {feedback('fullName')}

            </div>

            {/* Mobile Number */}

            <div className="mb-3">

                <label
                    htmlFor="phone"
                    className="form-label"
                >
                    <i
                        className="bi bi-telephone me-2"
                        aria-hidden="true"
                    />
                    Mobile Number
                </label>

                <div className="input-group">

                    <span className="input-group-text">
                        +
                    </span>

                    <input
                        id="countryCode"
                        name="countryCode"
                        type="tel"
                        inputMode="numeric"
                        autoComplete="tel-country-code"
                        aria-label="Country calling code"
                        className={fieldClass('countryCode')}
                        style={{
                            flex: '0 0 68px',
                            textAlign: 'center'
                        }}
                        value={form.countryCode}
                        onChange={change}
                        onBlur={() => blur('countryCode')}
                        aria-invalid={
                            Boolean(fieldError('countryCode'))
                        }
                        aria-describedby={
                            fieldError('countryCode')
                                ? 'countryCode-error'
                                : undefined
                        }
                        maxLength={3}
                        disabled={loading || sendingOtp}
                        required
                    />

                    <input
                        id="phone"
                        name="phone"
                        type="tel"
                        inputMode="numeric"
                        autoComplete="tel-national"
                        className={fieldClass('phone')}
                        placeholder={
                            form.countryCode === '91'
                                ? '10-digit mobile number'
                                : 'National phone number'
                        }
                        value={form.phone}
                        onChange={change}
                        onBlur={() => blur('phone')}
                        aria-invalid={Boolean(fieldError('phone'))}
                        aria-describedby={
                            fieldError('phone')
                                ? 'phone-error'
                                : undefined
                        }
                        maxLength={14}
                        disabled={loading || sendingOtp}
                        required
                    />

                </div>

                {feedback('countryCode')}
                {feedback('phone')}

                <small className="text-secondary">
                    Include the correct country calling code.
                </small>

            </div>

            {/* Email Address and Send OTP */}

            <div className="mb-3">

                <label
                    htmlFor="email"
                    className="form-label"
                >
                    <i
                        className="bi bi-envelope me-2"
                        aria-hidden="true"
                    />
                    Email Address
                </label>

                <div className="input-group">

                    <input
                        id="email"
                        name="email"
                        type="email"
                        className={fieldClass('email')}
                        placeholder="Enter your email address"
                        autoComplete="email"
                        value={form.email}
                        onChange={change}
                        onBlur={() => blur('email')}
                        aria-invalid={Boolean(fieldError('email'))}
                        aria-describedby={
                            fieldError('email')
                                ? 'email-error'
                                : undefined
                        }
                        maxLength={150}
                        disabled={loading || sendingOtp}
                        required
                    />

                    <button
                        type="button"
                        className="btn btn-outline-primary"
                        onClick={handleSendOtp}
                        disabled={
                            loading ||
                            sendingOtp ||
                            resendSeconds > 0
                        }
                    >
                        {sendingOtp
                            ? 'Sending...'
                            : resendSeconds > 0
                                ? `${resendSeconds}s`
                                : otpInfo
                                    ? 'Resend code(s)'
                                    : 'Send code(s)'
                        }
                    </button>

                </div>

                {feedback('email')}

                {/* OTP delivery message */}

                {otpMessage && (

                    <small
                        className="text-secondary d-block mt-2"
                        role="status"
                    >
                        {otpMessage}
                    </small>

                )}

            </div>

            {/* Email Verification OTP */}

            {otpInfo && (

                <div className="mb-3">

                    <label
                        htmlFor="otp"
                        className="form-label"
                    >
                        <i
                            className="bi bi-shield-lock me-2"
                            aria-hidden="true"
                        />
                        Email Verification OTP
                    </label>

                    <input
                        id="otp"
                        name="otp"
                        type="text"
                        inputMode="numeric"
                        autoComplete="one-time-code"
                        className={
                            'form-control text-center' +
                            (fieldError('otp') ? ' is-invalid' : '')
                        }
                        placeholder="Enter 6-digit OTP"
                        maxLength={6}
                        value={otp}
                        onChange={event => {

                            setOtp(
                                event.target.value
                                    .replace(/\D/g, '')
                                    .slice(0, 6)
                            );

                            setError('');

                            setServerErrors(previous => ({
                                ...previous,
                                otp: ''
                            }));
                        }}
                        aria-invalid={Boolean(fieldError('otp'))}
                        aria-describedby={
                            fieldError('otp')
                                ? 'otp-error otp-expiry'
                                : 'otp-expiry'
                        }
                        disabled={
                            loading ||
                            sendingOtp ||
                            expirySeconds === 0
                        }
                        required
                        style={{
                            letterSpacing: '5px',
                            fontWeight: 600
                        }}
                    />

                    {feedback('otp')}
                    {feedback('challengeId')}

                    {/* OTP expiry countdown */}

                    <small
                        id="otp-expiry"
                        className={
                            expirySeconds > 0
                                ? 'text-secondary d-block mt-2'
                                : 'text-danger d-block mt-2'
                        }
                    >
                        {expirySeconds > 0
                            ? `OTP expires in ${
                                Math.floor(expirySeconds / 60)
                            }:${String(
                                expirySeconds % 60
                            ).padStart(2, '0')}`
                            : 'OTP expired. Please request a new OTP.'
                        }
                    </small>

                </div>

            )}

            {/* Server-controlled mobile ownership challenge */}
            {otpInfo?.phoneOtpRequired && (
                <div className="mb-3">
                    <label htmlFor="phoneOtp" className="form-label">
                        <i className="bi bi-phone me-2" aria-hidden="true" />
                        Mobile Verification OTP
                    </label>
                    <input
                        id="phoneOtp"
                        name="phoneOtp"
                        type="text"
                        inputMode="numeric"
                        autoComplete="one-time-code"
                        className={'form-control text-center' +
                            (fieldError('phoneOtp') ? ' is-invalid' : '')}
                        placeholder="Enter 6-digit SMS OTP"
                        maxLength={6}
                        value={phoneOtp}
                        onChange={event => {
                            setPhoneOtp(event.target.value.replace(/\D/g, '').slice(0, 6));
                            setError('');
                            setServerErrors(previous => ({ ...previous, phoneOtp: '' }));
                        }}
                        aria-invalid={Boolean(fieldError('phoneOtp'))}
                        disabled={loading || sendingOtp || expirySeconds === 0}
                        required
                    />
                    {feedback('phoneOtp')}
                    <small className="text-secondary d-block mt-2">
                        Check your mobile inbox. Both codes are required.
                        {expirySeconds === 0 && resendSeconds > 0
                            ? ` Wait ${resendSeconds} seconds before requesting new codes.`
                            : ''}
                    </small>
                </div>
            )}

            {/* Password */}

            <div className="mb-3">

                <label
                    htmlFor="password"
                    className="form-label"
                >
                    <i
                        className="bi bi-lock me-2"
                        aria-hidden="true"
                    />
                    Password
                </label>

                <div className="input-group password-input-group">

                    <input
                        id="password"
                        name="password"
                        type={showPassword ? 'text' : 'password'}
                        className={fieldClass('password')}
                        placeholder="Create your password"
                        autoComplete="new-password"
                        value={form.password}
                        onChange={change}
                        onBlur={() => blur('password')}
                        aria-invalid={Boolean(fieldError('password'))}
                        aria-describedby={
                            fieldError('password')
                                ? 'passwordHelp password-error'
                                : 'passwordHelp'
                        }
                        disabled={loading}
                        required
                    />

                    <button
                        type="button"
                        className="btn btn-outline-secondary password-toggle-btn"
                        aria-label={
                            showPassword
                                ? 'Hide password'
                                : 'Show password'
                        }
                        aria-controls="password"
                        aria-pressed={showPassword}
                        onClick={() =>
                            setShowPassword(previous => !previous)
                        }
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

            {/* Address */}

            <div className="mb-3">

                <label
                    htmlFor="address"
                    className="form-label"
                >
                    <i
                        className="bi bi-geo-alt me-2"
                        aria-hidden="true"
                    />
                    Address
                </label>

                <textarea
                    id="address"
                    name="address"
                    className={fieldClass('address')}
                    placeholder="Enter your residential address"
                    autoComplete="street-address"
                    value={form.address}
                    onChange={change}
                    onBlur={() => blur('address')}
                    aria-invalid={Boolean(fieldError('address'))}
                    aria-describedby={
                        fieldError('address')
                            ? 'address-error'
                            : undefined
                    }
                    rows={3}
                    maxLength={250}
                    disabled={loading}
                    required
                />

                {feedback('address')}

                <small className="text-secondary">
                    {form.address.length}/250 characters
                </small>

            </div>

            {/* Verify OTP and Register Button */}

            <button
                type="submit"
                className="btn btn-primary w-100 mt-3"
                disabled={loading || sendingOtp}
            >
                {loading
                    ? 'Verifying & Registering...'
                    : 'Verify OTP & Register'
                }
            </button>

            {/* Login Link */}

            <p className="text-center mt-4 mb-0">

                Already registered?{' '}

                <Link to="/login">
                    Login
                </Link>

            </p>

        </form>
    );
}
