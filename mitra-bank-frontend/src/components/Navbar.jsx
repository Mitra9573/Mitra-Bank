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

                    <Link

                        to="/customer/profile"

                        className="profile-avatar-link"

                        aria-label="Open my profile"

                        title="View My Profile"

                    >

                        <ProfileAvatar size={42} />

                    </Link>

                ) : (

                    <i className="bi bi-person-circle user-icon" />

                )}

                {/* Customer name and role */}

                <div className="navbar-user-details">

                    <strong>

                        {user?.fullName}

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