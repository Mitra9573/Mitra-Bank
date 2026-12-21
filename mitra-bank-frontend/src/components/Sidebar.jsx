import {
    NavLink,
    useNavigate
} from 'react-router-dom';

import { useAuth } from '../context/AuthContext';

// ==========================================
// CUSTOMER SIDEBAR MENU ITEMS
// ==========================================

const menuItems = [

    {
        name: 'Dashboard',
        path: '/customer/dashboard',
        icon: 'bi-speedometer2',
        enabled: true
    },

    {
        name: 'My Accounts',
        path: '/customer/accounts',
        icon: 'bi-wallet2',
        enabled: true
    },

    {
        name: 'Beneficiaries',
        path: '/customer/beneficiaries',
        icon: 'bi-people',
        enabled: true
    },

    {
        name: 'Fund Transfer',
        path: '/customer/transfer',
        icon: 'bi-arrow-left-right',
        enabled: true
    },

    {
        name: 'Transactions',
        path: '/customer/transactions',
        icon: 'bi-clock-history',
        enabled: true
    },

    // ======================================
    // CUSTOMER PROFILE - NEW
    // ======================================

    {
        name: 'My Profile',
        path: '/customer/profile',
        icon: 'bi-person-circle',
        enabled: true
    }

];

// ==========================================
// MITRA BANK - CUSTOMER SIDEBAR
// ==========================================

export default function Sidebar({ isOpen, onClose }) {

    const { logout } = useAuth();

    const navigate = useNavigate();

    // ==========================================
    // LOGOUT FUNCTION
    // ==========================================

    const handleLogout = () => {

        logout();

        navigate('/login', { replace: true });

    };

    // ==========================================
    // SIDEBAR USER INTERFACE
    // ==========================================

    return (

        <aside

            className={`customer-sidebar ${isOpen ? 'sidebar-open' : ''}`}

        >

            {/* Sidebar heading */}

            <div className="sidebar-heading">

                CUSTOMER PORTAL

            </div>

            {/* Sidebar navigation menu */}

            <nav className="sidebar-menu">

                {menuItems.map(item => (

                    item.enabled ? (

                        <NavLink

                            key={item.path}

                            to={item.path}

                            onClick={onClose}

                            className={({ isActive }) =>

                                `sidebar-link ${isActive ? 'active' : ''}`

                            }

                        >

                            <i className={`bi ${item.icon}`} />

                            <span>

                                {item.name}

                            </span>

                        </NavLink>

                    ) : (

                        <button

                            key={item.path}

                            type="button"

                            className="sidebar-link sidebar-disabled"

                            disabled

                        >

                            <i className={`bi ${item.icon}`} />

                            <span>

                                {item.name}

                            </span>

                            <small>Coming</small>

                        </button>

                    )

                ))}

            </nav>

            {/* Sidebar bottom section */}

            <div className="sidebar-bottom">

                <button

                    type="button"

                    className="sidebar-link sidebar-logout"

                    onClick={handleLogout}

                >

                    <i className="bi bi-box-arrow-right" />

                    <span>Logout</span>

                </button>

            </div>

        </aside>

    );

}
