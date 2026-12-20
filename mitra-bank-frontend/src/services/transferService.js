
const API_BASE_URL =
    import.meta.env.VITE_API_URL || "http://localhost:8080";

const getToken = () => {
    return (
        localStorage.getItem("token") ||
        localStorage.getItem("jwtToken") ||
        localStorage.getItem("authToken")
    );
};

const getHeaders = () => {
    const token = getToken();

    if (!token) {
        throw new Error("Please login again. Authentication token not found.");
    }

    return {
        "Content-Type": "application/json",
        "Authorization": `Bearer ${token}`
    };
};

const handleResponse = async (response) => {
    const data = await response.json().catch(() => ({}));

    if (!response.ok) {
        throw new Error(
            data.message ||
            data.detail ||
            data.error ||
            `Request failed: ${response.status}`
        );
    }

    return data;
};

export const getTransferOptions = async () => {
    const response = await fetch(
        `${API_BASE_URL}/api/transfers/options`,
        {
            method: "GET",
            headers: getHeaders()
        }
    );

    return handleResponse(response);
};

export const transferMoney = async (transferData) => {
    const response = await fetch(
        `${API_BASE_URL}/api/transfers`,
        {
            method: "POST",
            headers: getHeaders(),
            body: JSON.stringify(transferData)
        }
    );

    return handleResponse(response);
};
