import React from 'react';

import ReactDOM from 'react-dom/client';

import { BrowserRouter } from 'react-router-dom';

import { AuthProvider } from './context/AuthContext';
import { ProfilePhotoProvider } from './context/ProfilePhotoContext';

import 'bootstrap/dist/css/bootstrap.min.css';

import 'bootstrap-icons/font/bootstrap-icons.css';

import './styles/global.css';

import App from './App.jsx';

import "./styles/bankingTheme.css";

import './styles/bankingUnified.css';

ReactDOM.createRoot(

    document.getElementById('root')

).render(

    <React.StrictMode>

        <BrowserRouter>

            <AuthProvider>

                <ProfilePhotoProvider>
                    <App />
                </ProfilePhotoProvider>

            </AuthProvider>

        </BrowserRouter>

    </React.StrictMode>

);
