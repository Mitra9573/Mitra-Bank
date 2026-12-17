import { useAuth } from '../context/AuthContext';

import {

    useProfilePhoto

} from '../context/ProfilePhotoContext';

import '../styles/profile.css';

export default function ProfileAvatar({ size = 42 }) {

    const { user } = useAuth();

    const { photoUrl } = useProfilePhoto();

    // Generate customer name initials

    const initials = (user?.fullName || 'Customer')

        .trim()

        .split(/\s+/)

        .slice(0, 2)

        .map(part => part.charAt(0).toUpperCase())

        .join('') || 'C';

    return (

        <span

            className="profile-avatar"

            style={{

                width: size,

                height: size

            }}

        >

            {photoUrl ? (

                <img

                    src={photoUrl}

                    alt="Customer profile photo"

                />

            ) : (

                <span>

                    {initials}

                </span>

            )}

        </span>

    );

}