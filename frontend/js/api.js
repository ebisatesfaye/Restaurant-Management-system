/**
 * REST API client using native fetch() for the Java HttpServer backend.
 */
const ApiClient = (() => {
    // use this for online deployment.
    const DEFAULT_BASE_URL = "https://restaurant-management-system-ybil.onrender.com/api";
    // const DEFAULT_BASE_URL = "http://localhost:8080/api";
    const TOKEN_KEY = "rms_token";
    const USER_KEY = "rms_user";
    const BASE_KEY = "rms_api_base";

    function getBaseUrl() {
        return localStorage.getItem(BASE_KEY) || DEFAULT_BASE_URL;
    }

    function getToken() {
        return localStorage.getItem(TOKEN_KEY);
    }

    function getUser() {
        const raw = localStorage.getItem(USER_KEY);
        if (!raw) return null;
        try {
            return JSON.parse(raw);
        } catch (e) {
            return null;
        }
    }

    function setSession(token, user) {
        if (token) localStorage.setItem(TOKEN_KEY, token);
        if (user) localStorage.setItem(USER_KEY, JSON.stringify(user));
    }

    function clearSession() {
        localStorage.removeItem(TOKEN_KEY);
        localStorage.removeItem(USER_KEY);
    }

    async function request(path, options = {}) {
        const headers = {
            "Content-Type": "application/json",
            ...(options.headers || {})
        };

        const token = getToken();
        if (token) {
            headers["Authorization"] = "Bearer " + token;
        }

        let response;
        try {
            response = await fetch(getBaseUrl() + path, {
                method: options.method || "GET",
                headers,
                body: options.body !== undefined ? JSON.stringify(options.body) : undefined
            });
        } catch (networkErr) {
            throw new Error("Cannot reach backend REST API at " + getBaseUrl() + ". Ensure the Java server is running.");
        }

        const text = await response.text();
        let data = null;
        if (text) {
            try {
                data = JSON.parse(text);
            } catch (e) {
                data = { message: text };
            }
        }

        if (!response.ok) {
            const method = (options.method || "GET").toUpperCase();
            const isAuthCredentialCheck =
                path === "/auth/login"
                || path === "/auth/register"
                || path === "/auth/change-password"
                || path === "/auth/change-email"
                || (path === "/auth/me" && method === "DELETE");
            if (response.status === 401 && !isAuthCredentialCheck) {
                clearSession();
                const currentPage = window.location.pathname.split("/").pop() || "dashboard.html";
                if (currentPage !== "login.html" && currentPage !== "register.html") {
                    const redirectTarget = currentPage + (window.location.search || "");
                    window.location.href = "login.html?expired=1&redirect=" + encodeURIComponent(redirectTarget);
                }
            }
            const errMsg = (data && (data.error || data.message)) || ("Request failed with status " + response.status);
            const err = new Error(errMsg);
            err.status = response.status;
            throw err;
        }

        return data;
    }

    return {
        getBaseUrl,
        getToken,
        getUser,
        setSession,
        clearSession,

        // Auth & Profile
        register: (payload) => request("/auth/register", { method: "POST", body: payload }),
        login: (payload) => request("/auth/login", { method: "POST", body: payload }),
        logout: () => request("/auth/logout", { method: "POST" }),
        getMe: () => request("/auth/me"),
        getProfileSummary: () => request("/auth/me/summary"),
        updateProfile: (payload) => request("/auth/me", { method: "PUT", body: payload }),
        changeEmail: (payload) => request("/auth/change-email", { method: "POST", body: payload }),
        changePassword: (payload) => request("/auth/change-password", { method: "POST", body: payload }),
        deleteMyAccount: (payload) => request("/auth/me", { method: "DELETE", body: payload }),

        // Users (ADMIN)
        getUsers: () => request("/users"),
        createUser: (payload) => request("/users", { method: "POST", body: payload }),
        updateUser: (id, payload) => request("/users/" + id, { method: "PUT", body: payload }),
        deleteUser: (id) => request("/users/" + id, { method: "DELETE" }),

        // Restaurants
        getRestaurants: (search = "") => {
            const q = search ? "?search=" + encodeURIComponent(search) : "";
            return request("/restaurants" + q);
        },
        getRestaurant: (id) => request("/restaurants/" + id),
        createRestaurant: (payload) => request("/restaurants", { method: "POST", body: payload }),
        updateRestaurant: (id, payload) => request("/restaurants/" + id, { method: "PUT", body: payload }),
        deleteRestaurant: (id) => request("/restaurants/" + id, { method: "DELETE" }),

        // Menu Categories & Items
        getRestaurantMenu: (restaurantId) => request("/restaurants/" + restaurantId + "/menu"),
        getCategories: (restaurantId) => request("/restaurants/" + restaurantId + "/categories"),
        createCategory: (payload) => request("/categories", { method: "POST", body: payload }),
        updateCategory: (id, payload) => request("/categories/" + id, { method: "PUT", body: payload }),
        deleteCategory: (id) => request("/categories/" + id, { method: "DELETE" }),

        getMenuItems: (categoryId) => request("/categories/" + categoryId + "/items"),
        createMenuItem: (payload) => request("/menu-items", { method: "POST", body: payload }),
        updateMenuItem: (id, payload) => request("/menu-items/" + id, { method: "PUT", body: payload }),
        updateMenuItemAvailability: (id, availability) =>
            request("/menu-items/" + id + "/availability", { method: "PATCH", body: { availability } }),
        deleteMenuItem: (id) => request("/menu-items/" + id, { method: "DELETE" }),

        // Reservations
        createReservation: (payload) => request("/reservations", { method: "POST", body: payload }),
        getReservations: (filters = {}) => {
            const params = new URLSearchParams();
            if (filters.status) params.set("status", filters.status);
            if (filters.restaurantId) params.set("restaurantId", filters.restaurantId);
            const qs = params.toString();
            return request("/reservations" + (qs ? "?" + qs : ""));
        },
        getReservation: (id) => request("/reservations/" + id),
        updateReservationStatus: (id, status) =>
            request("/reservations/" + id + "/status", { method: "PUT", body: { status } }),
        deleteReservation: (id) => request("/reservations/" + id, { method: "DELETE" }),

        // Reviews
        createReview: (payload) => request("/reviews", { method: "POST", body: payload }),
        updateReview: (id, payload) => request("/reviews/" + id, { method: "PUT", body: payload }),
        deleteReview: (id) => request("/reviews/" + id, { method: "DELETE" }),
        getRestaurantReviews: (restaurantId) => request("/restaurants/" + restaurantId + "/reviews"),
        getRecentReviews: () => request("/reviews"),

        // Statistics
        getStatistics: () => request("/statistics")
    };
})();
