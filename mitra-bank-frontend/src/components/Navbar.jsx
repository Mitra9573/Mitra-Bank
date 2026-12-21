import { useRef } from 'react';
import { useProfilePhoto } from '../context/ProfilePhotoContext';
import {

    Link,
    useNavigate

} from 'react-router-dom';

import { useAuth } from '../context/AuthContext';

import ProfileAvatar from './ProfileAvatar';

// ==========================================
// MITRA BANK - CUSTOMER NAVBAR
// ==========================================

export default function Navbar({ onToggleSidebar }) {

    const { user, logout } = useAuth();

    const navigate = useNavigate();
    const fileInput = useRef(null);
    const { choosePhoto } = useProfilePhoto();

    const handlePhoto = event => {
        const file = event.target.files?.[0];
        event.target.value = '';
        if (!file) return;
        choosePhoto(file);
        navigate('/customer/profile');
    };

    // ==========================================
    // 1. HANDLE LOGOUT
    // ==========================================

    const handleLogout = () => {

        logout();

        navigate('/login', { replace: true });

    };

    // ==========================================
    // 2. NAVBAR USER INTERFACE
    // ==========================================

    return (

        <header className="customer-navbar">

            {/* ==================================
                BANK BRAND SECTION
            ================================== */}

            <div className="navbar-brand-section">

                {/* Mobile sidebar toggle */}

                <button

                    type="button"

                    className="mobile-menu-button"

                    onClick={onToggleSidebar}

                    aria-label="Toggle navigation"

                >

                    <i className="bi bi-list" />

                </button>

                {/* Bank logo */}

                <i className="bi bi-bank bank-logo" />

                {/* Bank name */}

                <div>

                    <h4>Mitra Bank</h4>

                    <small>

                        Digital Banking Platform

                    </small>

                </div>

            </div>

            {/* ==================================
                CUSTOMER INFORMATION SECTION
            ================================== */}

            <div className="navbar-user-section">

                {/* Customer profile photo - NEW */}

                {user?.role === 'CUSTOMER' ? (

                    <>
                        <input ref={fileInput} type="file" accept="image/jpeg,image/png"
                            hidden onChange={handlePhoto} aria-label="Choose profile picture" />
                        <button type="button" className="profile-avatar-link btn p-0 border-0"
                            aria-label="Upload or change profile picture" title="Change profile picture"
                            onClick={() => fileInput.current?.click()}>
                            <ProfileAvatar size={42} />
                        </button>
                    </>

                ) : (

                    <i className="bi bi-person-circle user-icon" />

                )}

                {/* Customer name and role */}

                <div className="navbar-user-details">

                    <strong>

                        {user?.role === 'CUSTOMER'
                            ? <Link className="text-reset text-decoration-none" to="/customer/profile">{user.fullName}</Link>
                            : user?.fullName}

                    </strong>

                    <small>

                        {user?.role}

                    </small>

                </div>

                {/* Logout button */}

                <button

                    type="button"

                    className="navbar-logout-button"

                    onClick={handleLogout}

                >

                    <i className="bi bi-box-arrow-right me-2" />

                    Logout

                </button>

            </div>

        </header>

    );

}
