import { useProfilePhoto } from '../context/ProfilePhotoContext';

export default function ProfileAvatar({ size = 42 }) {
    const { photoUrl } = useProfilePhoto();
    return (
        <span className="profile-avatar" style={{ width: size, height: size, fontSize: Math.round(size * .65) }}>
            {photoUrl ? <img src={photoUrl} alt="Profile photo" />
                : <i className="bi bi-person-circle" aria-hidden="true" />}
        </span>
    );
}
