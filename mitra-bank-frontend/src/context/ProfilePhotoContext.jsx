import { createContext, useContext, useEffect, useState, useCallback, useMemo } from 'react';
import { useAuth } from './AuthContext';
import { getProfileImage } from '../services/profileService';

const ProfilePhotoContext = createContext(null);

export function ProfilePhotoProvider({ children }) {
    const parent = useContext(ProfilePhotoContext);
    // Existing customer layouts can continue wrapping this provider without duplicate requests.
    return parent ? children : <ProfilePhotoProviderInner>{children}</ProfilePhotoProviderInner>;
}

function ProfilePhotoProviderInner({ children }) {
    const { user } = useAuth();
    const customerId = user?.role === 'CUSTOMER' ? user.customerId : null;
    const [state, setState] = useState({ owner: null, url: null, loading: false, error: '' });
    const [revision, setRevision] = useState(0);
    const [selection, setSelection] = useState(null);
    const refreshPhoto = useCallback(() => setRevision(n => n + 1), []);

    useEffect(() => {
        if (!customerId) {
            setState({ owner: null, url: null, loading: false, error: '' });
            setSelection(null);
            return;
        }
        const controller = new AbortController();
        let active = true;
        let objectUrl = null;
        setState({ owner: customerId, url: null, loading: true, error: '' });
        getProfileImage(controller.signal).then(blob => {
            if (!active) return;
            objectUrl = blob ? URL.createObjectURL(blob) : null;
            setState({ owner: customerId, url: objectUrl, loading: false, error: '' });
        }).catch(() => {
            if (active) setState({ owner: customerId, url: null, loading: false, error: 'Unable to load profile photo.' });
        });
        return () => {
            active = false;
            controller.abort();
            if (objectUrl) URL.revokeObjectURL(objectUrl);
        };
    }, [customerId, revision]);

    const choosePhoto = useCallback(file => setSelection(file ? { owner: customerId, file } : null), [customerId]);
    const value = useMemo(() => ({
        photoUrl: state.owner === customerId ? state.url : null,
        photoLoading: Boolean(customerId) && (state.owner !== customerId || state.loading),
        photoError: state.owner === customerId ? state.error : '',
        refreshPhoto,
        chosenPhoto: selection?.owner === customerId ? selection.file : null,
        choosePhoto
    }), [state, customerId, selection, refreshPhoto, choosePhoto]);

    return <ProfilePhotoContext.Provider value={value}>{children}</ProfilePhotoContext.Provider>;
}

export function useProfilePhoto() {
    const context = useContext(ProfilePhotoContext);
    if (!context) throw new Error('useProfilePhoto must be used inside ProfilePhotoProvider');
    return context;
}

export default ProfilePhotoProvider;
