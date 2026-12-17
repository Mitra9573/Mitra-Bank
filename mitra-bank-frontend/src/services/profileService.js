import api from '../api/axiosInstance';

// ==========================================
// 1. GET CUSTOMER PROFILE
// ==========================================

export async function getProfile(signal) {

    const response = await api.get('/profile', {
        signal
    });

    return response.data;
}

// ==========================================
// 2. GET CUSTOMER PROFILE IMAGE
// ==========================================

export async function getProfileImage(signal) {

    try {

        const response = await api.get(

            '/profile/image',

            {
                responseType: 'blob',
                signal
            }

        );

        return response.data;

    } catch (error) {

        if (error.response?.status === 404) {

            return null;

        }

        throw error;

    }
}

// ==========================================
// 3. UPLOAD PROFILE IMAGE
// ==========================================

export async function uploadProfileImage(file) {

    const formData = new FormData();

    formData.append('file', file);

    await api.put(

        '/profile/image',

        formData,

        {
            headers: {
                'Content-Type': 'multipart/form-data'
            }
        }

    );
}

// ==========================================
// 4. DELETE PROFILE IMAGE
// ==========================================

export async function deleteProfileImage() {

    await api.delete('/profile/image');

}