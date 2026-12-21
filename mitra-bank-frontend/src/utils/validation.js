import Decimal from 'decimal.js';
export const NAME_PATTERN = /^[\p{L}\p{M}][\p{L}\p{M} .’'-]*$/u;
export const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[a-zA-Z]{2,}$/;
export const PHONE_PATTERN = /^(?:\+91[6-9][0-9]{9}|\+(?!91)[1-9][0-9]{6,14})$/;

export function passwordChecks(password) {
    return [
        { key: 'length', label: 'At least 15 characters', valid: [...password].length >= 15 },
        { key: 'uppercase', label: 'One uppercase letter (A–Z)', valid: /[A-Z]/.test(password) },
        { key: 'lowercase', label: 'One lowercase letter (a–z)', valid: /[a-z]/.test(password) },
        { key: 'number', label: 'One number', valid: /[0-9]/.test(password) },
        { key: 'special', label: 'One special character', valid: [...password].some(c => {
            const n = c.charCodeAt(0);
            return n >= 33 && n <= 126 && !/[A-Za-z0-9]/.test(c);
        }) },
        { key: 'bytes', label: 'At most 72 UTF-8 bytes', valid: password.length > 0 && new TextEncoder().encode(password).length <= 72 },
        { key: 'controls', label: 'No control characters', valid: password.length > 0 && !/[\u0000-\u001F\u007F-\u009F]/.test(password) }
    ];
}
export const passwordValid = value => passwordChecks(value).every(rule => rule.valid);

export function registrationPayload(form) {
    return {
        fullName: form.fullName.trim(),
        email: form.email.trim().toLowerCase(),
        password: form.password,
        phone: '+' + form.countryCode.trim() + form.phone.trim(),
        address: form.address.trim()
    };
}

export function validateRegistration(form) {
    const data = registrationPayload(form);
    const errors = {};
    if (!data.fullName) errors.fullName = 'Full name is required.';
    else if (data.fullName.length < 3 || data.fullName.length > 100)
        errors.fullName = 'Full name must contain 3 to 100 characters.';
    else if (!NAME_PATTERN.test(data.fullName))
        errors.fullName = 'Enter a valid name without numbers.';
    if (!data.email) errors.email = 'Email is required.';
    else if (data.email.length > 150 || !EMAIL_PATTERN.test(data.email))
        errors.email = 'Enter a valid email address (maximum 150 characters).';
    if (!data.password) errors.password = 'Password is required.';
    else if (!passwordValid(data.password)) errors.password = 'Complete all password requirements.';
    if (!/^[1-9][0-9]{0,2}$/.test(form.countryCode))
        errors.countryCode = 'Enter a country calling code (1–3 digits).';
    if (!/^[0-9]+$/.test(form.phone) || !PHONE_PATTERN.test(data.phone))
        errors.phone = form.countryCode === '91'
            ? 'Enter a 10-digit Indian mobile number starting with 6, 7, 8 or 9.'
            : 'Enter a valid number including the international country code.';
    if (data.address.length < 10 || data.address.length > 250)
        errors.address = 'Address must contain 10 to 250 characters.';
    return errors;
}