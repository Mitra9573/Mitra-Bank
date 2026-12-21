// ==========================================
// MITRA BANK - CENTRALIZED ERROR HANDLER
// ==========================================
export const getFieldErrors = error => {
    const data = error?.response?.data;
    const result = data?.fieldErrors ?? data?.errors;
    if (!result || typeof result !== 'object' || Array.isArray(result)) return {};
    return Object.fromEntries(Object.entries(result).filter(
        ([, value]) => typeof value === 'string' && value.trim()
    ));
};

export const getErrorMessage = error => {
    if (!error?.response) return 'Unable to connect to the server. Please try again.';
    const { status, data } = error.response;
    const fields = getFieldErrors(error);
    if (Object.keys(fields).length) return Object.values(fields).join(' | ');
    if (Array.isArray(data?.errors)) {
        const messages = data.errors.map(item => typeof item === 'string'
            ? item : item?.defaultMessage || item?.message).filter(Boolean);
        if (messages.length) return messages.join(' | ');
    }
    if ([400,401,403,404,409,413,415,422,429].includes(status)
        && typeof data?.message === 'string' && data.message.trim()) {
        return data.message;
    }
    const messages = {
        400: 'Invalid request. Please verify the entered details.',
        401: 'Invalid credentials or session expired.',
        403: 'You do not have permission to perform this action.',
        404: 'Requested resource was not found.',
        409: 'The request conflicts with existing data.',
        413: 'The selected file is too large.',
        415: 'Unsupported file type.',
        422: 'Please verify the submitted information.',
        429: 'Too many requests. Please try again later.',
        500: 'Internal server error. Please try again later.',
        503: 'Service temporarily unavailable.'
    };
    return messages[status] ?? 'Something went wrong. Please try again.';
};