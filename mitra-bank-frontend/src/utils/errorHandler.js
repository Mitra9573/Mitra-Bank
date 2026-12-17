// ==========================================
// MITRA BANK - CENTRALIZED ERROR HANDLER
// ==========================================

export const getErrorMessage = (error) => {

    // Backend connection failure

    if (!error?.response) {

        return 'Unable to connect to the server. Please try again.';

    }

    const status = error.response.status;

    const data = error.response.data;

    // Field-level validation errors

    if (
        data?.errors &&
        typeof data.errors === 'object' &&
        !Array.isArray(data.errors)
    ) {

        const messages = Object.entries(data.errors)
            .filter(([, message]) =>
                typeof message === 'string'
            )
            .map(([field, message]) =>
                `${field}: ${message}`
            );

        if (messages.length > 0) {

            return messages.join(' | ');

        }

    }

    // Array-based validation errors

    if (Array.isArray(data?.errors)) {

        const messages = data.errors
            .map(item => {

                if (typeof item === 'string') {
                    return item;
                }

                const message =
                    item?.defaultMessage || item?.message;

                return message
                    ? `${item.field ? item.field + ': ' : ''}${message}`
                    : '';

            })
            .filter(Boolean);

        if (messages.length > 0) {

            return messages.join(' | ');

        }

    }

    // Backend-provided business error

    if (
        [400, 401, 403, 404, 409, 422, 429].includes(status)
        && typeof data?.message === 'string'
        && data.message.trim()
    ) {

        return data.message;

    }

    // HTTP status based messages

    switch (status) {

        case 400:
            return 'Invalid request. Please verify the entered details.';

        case 401:
            return 'Invalid credentials or session expired.';

        case 403:
            return 'You do not have permission to perform this action.';

        case 404:
            return 'Requested resource was not found.';

        case 409:
            return 'The record already exists or conflicts with existing data.';

        case 422:
            return 'Please verify the submitted information.';

        case 429:
            return 'Too many requests. Please try again later.';

        case 500:
            return 'Internal server error. Please try again later.';

        case 503:
            return 'Service temporarily unavailable.';

        default:
            return 'Something went wrong. Please try again.';

    }

};