import {

    createContext,
    useContext,
    useEffect,
    useState

} from 'react';

import {

    getProfileImage

} from '../services/profileService';

// ==========================================
// CREATE CONTEXT
// ==========================================

const ProfilePhotoContext = createContext(null);

// ==========================================
// PROFILE PHOTO PROVIDER
// ==========================================

export function ProfilePhotoProvider({ children }) {

    const [photoUrl, setPhotoUrl] = useState(null);

    const [photoLoading, setPhotoLoading] = useState(true);

    const [photoError, setPhotoError] = useState('');

    const [revision, setRevision] = useState(0);

    // Refresh photo after upload or deletion

    const refreshPhoto = () => {

        setPhotoLoading(true);

        setRevision(previous => previous + 1);

    };

    // Load photo from backend

    useEffect(() => {

        const controller = new AbortController();

        let active = true;

        let objectUrl = null;

        setPhotoUrl(null);

        setPhotoLoading(true);

        setPhotoError('');

        const loadPhoto = async () => {

            try {

                const blob = await getProfileImage(
                    controller.signal
                );

                if (!active) return;

                if (blob) {

                    objectUrl = URL.createObjectURL(blob);

                    setPhotoUrl(objectUrl);

                }

            } catch {

                if (active) {

                    setPhotoError(
                        'Unable to load profile photo.'
                    );

                }

            } finally {

                if (active) {

                    setPhotoLoading(false);

                }

            }

        };

        loadPhoto();

        return () => {

            active = false;

            controller.abort();

            if (objectUrl) {

                URL.revokeObjectURL(objectUrl);

            }

        };

    }, [revision]);

    return (

        <ProfilePhotoContext.Provider

            value={{

                photoUrl,

                photoLoading,

                photoError,

                refreshPhoto

            }}

        >

            {children}

        </ProfilePhotoContext.Provider>

    );

}

// ==========================================
// CUSTOM HOOK
// ==========================================

export function useProfilePhoto() {

    const context = useContext(ProfilePhotoContext);

    if (!context) {

        throw new Error(
            'ProfilePhotoProvider is missing'
        );

    }

    return context;

}