const storageKey = customerId => 'mitra:pending-transfer:v2:' + customerId;

async function fingerprint(request) {
    if (!globalThis.crypto?.subtle || typeof globalThis.crypto.randomUUID !== 'function') {
        throw new Error('Use HTTPS or localhost for a secure transfer.');
    }
    const bytes = new TextEncoder().encode(JSON.stringify(request));
    const digest = await crypto.subtle.digest('SHA-256', bytes);
    return Array.from(new Uint8Array(digest), byte => byte.toString(16).padStart(2, '0')).join('');
}

// No bearer token or full payment details are persisted, only an attempt key and hash.
// Keep one unresolved logical attempt per user in this browser tab.
export async function acquireTransferAttempt(customerId, request) {
    if (!customerId) throw new Error('Please sign in again.');
    const hash = await fingerprint(request);
    const slot = storageKey(customerId);
    let prior;
    try {
        const raw = sessionStorage.getItem(slot);
        if (raw) prior = JSON.parse(raw);
    } catch {
        throw new Error('Transfer retry storage is unavailable. Check transaction history before retrying.');
    }
    if (prior) {
        if (prior.fingerprint !== hash ||
            !/^[A-Za-z0-9_-]{1,100}$/.test(prior.key ?? '')) {
            throw new Error('An earlier transfer may still be unresolved. Retry the original details or contact support after checking transaction history.');
        }
        return { key: prior.key, reused: true };
    }
    const key = crypto.randomUUID();
    try { sessionStorage.setItem(slot, JSON.stringify({ key, fingerprint: hash })); }
    catch { throw new Error('Cannot securely save the transfer retry key. No transfer was submitted.'); }
    return { key, reused: false };
}

export function clearTransferAttempt(customerId, key) {
    try {
        const slot = storageKey(customerId);
        const current = JSON.parse(sessionStorage.getItem(slot) || 'null');
        if (current?.key === key) sessionStorage.removeItem(slot);
    } catch {
        // A retained key is safer than losing an unresolved key.
    }
}