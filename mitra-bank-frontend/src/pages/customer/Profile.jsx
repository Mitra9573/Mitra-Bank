import { useEffect, useRef, useState } from 'react';

import ProfileAvatar from '../../components/ProfileAvatar';

import {

    useProfilePhoto

} from '../../context/ProfilePhotoContext';

import {

    getProfile,
    uploadProfileImage,
    deleteProfileImage

} from '../../services/profileService';

import '../../styles/profile.css';
import EmailVerification from '../../components/EmailVerification';

// ==========================================
// IMAGE VALIDATION CONSTANTS
// ==========================================

const MAX_IMAGE_SIZE = 2 * 1024 * 1024;

const ALLOWED_TYPES = [

    'image/jpeg',

    'image/png'

];

// ==========================================
// ERROR HANDLING
// ==========================================

function getMessage(error) {

    if (error.response?.status === 413) {

        return 'Photo must be 2 MB or smaller.';

    }

    if (error.response?.status === 415) {

        return 'Only JPG and PNG images are supported.';

    }

    if (error.response?.status === 401) {

        return 'Your session expired. Please login again.';

    }

    if (error.response?.status === 403) {

        return 'You do not have permission.';

    }

    const message = error.response?.data?.message;

    return typeof message === 'string'

        ? message

        : 'Unable to complete the request. Please try again.';

}

// ==========================================
// PROFILE COMPONENT
// ==========================================

export default function Profile() {

    const {

        photoUrl,

        photoLoading,

        photoError,

        refreshPhoto, chosenPhoto, choosePhoto

    } = useProfilePhoto();

    // Customer information

    const [profile, setProfile] = useState(null);

    const [loading, setLoading] = useState(true);

    const [loadError, setLoadError] = useState('');

    const [reload, setReload] = useState(0);

    // Image management

    const [file, setFile] = useState(null);
    const fileInput = useRef(null);

    const [preview, setPreview] = useState(null);

    const [inputKey, setInputKey] = useState(0);

    const [saving, setSaving] = useState(false);

    const [error, setError] = useState('');

    const [success, setSuccess] = useState('');

    // ==========================================
    // GET CUSTOMER INFORMATION
    // ==========================================

    useEffect(() => {

        const controller = new AbortController();

        let active = true;

        setLoading(true);

        setLoadError('');

        const loadProfile = async () => {

            try {

                const data = await getProfile(
                    controller.signal
                );

                if (active) {

                    setProfile(data);

                }

            } catch (err) {

                if (active) {

                    setLoadError(getMessage(err));

                }

            } finally {

                if (active) {

                    setLoading(false);

                }

            }

        };

        loadProfile();

        return () => {

            active = false;

            controller.abort();

        };

    }, [reload]);

    // ==========================================
    // GENERATE IMAGE PREVIEW
    // ==========================================

    useEffect(() => {

        if (!file) {

            setPreview(null);

            return;

        }

        const url = URL.createObjectURL(file);

        setPreview(url);

        return () => {

            URL.revokeObjectURL(url);

        };

    }, [file]);

    useEffect(() => {
        if (!chosenPhoto) return;
        setError('');
        setSuccess('');
        if (!ALLOWED_TYPES.includes(chosenPhoto.type) || chosenPhoto.size === 0 || chosenPhoto.size > MAX_IMAGE_SIZE) {
            setFile(null);
            setError('Select a JPG or PNG image, 2 MB or smaller.');
        } else {
            setFile(chosenPhoto);
        }
        choosePhoto(null);
    }, [chosenPhoto, choosePhoto]);

    // ==========================================
    // CLEAR SELECTED IMAGE
    // ==========================================

    const clearSelection = () => {

        setFile(null);

        setInputKey(previous => previous + 1);

    };

    // ==========================================
    // SELECT PROFILE IMAGE
    // ==========================================

    const handleFileChange = event => {

        setError('');

        setSuccess('');

        const selectedFile = event.target.files?.[0];

        if (!selectedFile) {

            setFile(null);

            return;

        }

        if (!ALLOWED_TYPES.includes(selectedFile.type)) {

            clearSelection();

            setError(
                'Please select a JPG or PNG image.'
            );

            return;

        }

        if (

            selectedFile.size === 0 ||

            selectedFile.size > MAX_IMAGE_SIZE

        ) {

            clearSelection();

            setError(
                'Image must be non-empty and 2 MB or smaller.'
            );

            return;

        }

        setFile(selectedFile);

    };

    // ==========================================
    // UPLOAD IMAGE
    // ==========================================

    const handleUpload = async event => {

        event.preventDefault();

        if (!file || saving || photoLoading) return;

        setSaving(true);

        setError('');

        setSuccess('');

        try {

            await uploadProfileImage(file);

            clearSelection();

            refreshPhoto();

            setSuccess(
                'Profile photo saved successfully.'
            );

        } catch (err) {

            setError(getMessage(err));

        } finally {

            setSaving(false);

        }

    };

    // ==========================================
    // DELETE IMAGE
    // ==========================================

    const handleDelete = async () => {

        if (saving || photoLoading) return;

        const confirmed = window.confirm(

            'Are you sure you want to remove your profile photo?'

        );

        if (!confirmed) return;

        setSaving(true);

        setError('');

        setSuccess('');

        try {

            await deleteProfileImage();

            clearSelection();

            refreshPhoto();

            setSuccess(
                'Profile photo removed successfully.'
            );

        } catch (err) {

            setError(getMessage(err));

        } finally {

            setSaving(false);

        }

    };

    // ==========================================
    // USER INTERFACE
    // ==========================================

    return (

        <section className="profile-page">

            {/* Page heading */}

            <header className="profile-heading">

                <h2>

                    <i className="bi bi-person-circle me-2" />

                    My Profile

                </h2>

                <p>

                    Manage your profile photo and view
                    your personal information.

                </p>

            </header>

            {/* Loading */}

            {loading && (

                <div className="profile-panel">

                    Loading customer profile...

                </div>

            )}

            {/* Error */}

            {loadError && (

                <div className="alert alert-danger">

                    {loadError}

                    <button

                        type="button"

                        className="btn btn-outline-danger ms-3"

                        onClick={() => setReload(value => value + 1)}

                    >

                        Retry

                    </button>

                </div>

            )}

            {!loading && !loadError && profile && (

                <div className="profile-grid">

                    <EmailVerification
                        key={profile.customerId || profile.email}
                        email={profile.email}
                    />

                    {/* PROFILE PHOTO CARD */}

                    <div className="profile-panel">

                        <h4>Profile Photo</h4>

                        <button type="button" className="profile-photo-preview btn btn-link w-100"
                            aria-label="Choose or change profile photo"
                            onClick={() => fileInput.current?.click()} disabled={saving}>

                            {preview ? (

                                <span className="profile-avatar profile-large-avatar">

                                    <img

                                        src={preview}

                                        alt="Selected photo preview"

                                    />

                                </span>

                            ) : (

                                <ProfileAvatar size={150} />

                            )}

                        </button>

                        <h5 className="text-center">

                            {profile.fullName}

                        </h5>

                        <p className="profile-role">

                            CUSTOMER

                        </p>

                        {photoLoading && (

                            <p>Loading photo...</p>

                        )}

                        {photoError && (

                            <div className="alert alert-warning">

                                {photoError}

                                <button

                                    type="button"

                                    className="btn btn-sm btn-outline-dark ms-2"

                                    onClick={refreshPhoto}

                                >

                                    Retry

                                </button>

                            </div>

                        )}

                        {error && (

                            <div className="alert alert-danger">

                                {error}

                            </div>

                        )}

                        {success && (

                            <div className="alert alert-success">

                                {success}

                            </div>

                        )}

                        <form onSubmit={handleUpload}>

                            <label

                                htmlFor="profileInput"

                                className="form-label"

                            >

                                Choose Profile Photo

                            </label>

                            <input

                                key={inputKey}
                                ref={fileInput}

                                id="profileInput"

                                type="file"

                                accept="image/jpeg,image/png"

                                className="form-control"

                                onChange={handleFileChange}

                                disabled={saving}

                            />

                            <p className="profile-help">

                                JPG or PNG only. Maximum 2 MB.
                                Maximum dimensions 2048 × 2048.

                            </p>

                            {file && (

                                <button

                                    type="button"

                                    className="btn btn-outline-light w-100 mb-2"

                                    onClick={clearSelection}

                                    disabled={saving}

                                >

                                    Cancel Selection

                                </button>

                            )}

                            <button

                                type="submit"

                                className="btn btn-primary w-100"

                                disabled={

                                    !file || saving || photoLoading

                                }

                            >

                                <i className="bi bi-cloud-upload me-2" />

                                {saving

                                    ? 'Please wait...'

                                    : 'Save Profile Photo'

                                }

                            </button>

                        </form>

                        <button

                            type="button"

                            className="btn btn-outline-danger w-100 mt-3"

                            onClick={handleDelete}

                            disabled={

                                !photoUrl || saving || photoLoading

                            }

                        >

                            <i className="bi bi-trash me-2" />

                            Remove Photo

                        </button>

                    </div>

                    {/* PERSONAL INFORMATION CARD */}

                    <div className="profile-panel">

                        <h4>

                            <i className="bi bi-person-vcard me-2" />

                            Personal Information

                        </h4>

                        <dl className="profile-details">

                            <div>

                                <dt>Customer ID</dt>

                                <dd>{profile.customerId}</dd>

                            </div>

                            <div>

                                <dt>Full Name</dt>

                                <dd>{profile.fullName}</dd>

                            </div>

                            <div>

                                <dt>Email Address</dt>

                                <dd>{profile.email}</dd>

                            </div>

                            <div>

                                <dt>Phone Number</dt>

                                <dd>{profile.phone || 'Not provided'}</dd>

                            </div>

                            <div>

                                <dt>Customer Role</dt>

                                <dd>{profile.role}</dd>

                            </div>

                            <div>

                                <dt>Customer Status</dt>

                                <dd>

                                    <span className={

                                        profile.status === 'ACTIVE'

                                            ? 'badge bg-success'

                                            : 'badge bg-secondary'

                                    }>

                                        {profile.status}

                                    </span>

                                </dd>

                            </div>

                            <div className="profile-address">

                                <dt>Address</dt>

                                <dd>

                                    {profile.address || 'Not provided'}

                                </dd>

                            </div>

                        </dl>

                    </div>

                </div>

            )}

        </section>

    );

}