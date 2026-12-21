import {
    createContext,
    useContext,
    useState,
    useEffect,
    useCallback
} from 'react';

import {
    setToken,
    clearToken
} from '../api/tokenStore';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {

    const [user, setUser] = useState(null);

    const logout = useCallback(() => {

        clearToken();

        setUser(null);

    }, []);

    const signIn = (response) => {

        if (
            !response.accessToken ||
            !['ADMIN', 'CUSTOMER'].includes(response.role)
        ) {
            throw new Error('Invalid authentication response');
        }

        setToken(response.accessToken);

        setUser({

            customerId: response.customerId,

            fullName: response.fullName,

            email: response.email,

            role: response.role,

            expiresAt: Date.now() +
                Number(response.expiresIn || 900) * 1000

        });

    };

    useEffect(() => {

        window.addEventListener(
            'bank:session-expired',
            logout
        );

        return () => {

            window.removeEventListener(
                'bank:session-expired',
                logout
            );

        };

    }, [logout]);

    useEffect(() => {

        if (!user) return;

        const timer = setTimeout(

            logout,

            Math.max(0, user.expiresAt - Date.now())

        );

        return () => clearTimeout(timer);

    }, [user, logout]);

    return (

        <AuthContext.Provider
            value={{
                user,
                signIn,
                logout,
                isAuthenticated: Boolean(user)
            }}
        >

            {children}

        </AuthContext.Provider>

    );

}

export function useAuth() {

    const context = useContext(AuthContext);

    if (!context) {
        throw new Error(
            'useAuth must be used inside AuthProvider'
        );
    }

    return context;

}
