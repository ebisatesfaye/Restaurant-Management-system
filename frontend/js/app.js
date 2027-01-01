/**
 * Shared UI helpers and page controllers for the Restaurant Management System.
 */
document.addEventListener("DOMContentLoaded", () => {
    const page = document.body.dataset.page || "";
    renderHeader(page);
    renderFooter();

    const initializers = {
        index: initHomePage,
        login: initLoginPage,
        register: initRegisterPage,
        dashboard: initDashboardPage,
        profile: initProfilePage,
        restaurants: initRestaurantsPage,
        menu: initMenuPage,
        reservations: initReservationsPage,
        reviews: initReviewsPage
    };

    if (initializers[page]) {
        initializers[page]();
    }
});

/* ---------------- Shared Helpers ---------------- */

function escapeHtml(value) {
    if (value === null || value === undefined) return "";
    return String(value)
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#39;");
}

function getQueryParam(name) {
    const params = new URLSearchParams(window.location.search);
    return params.get(name);
}

function showBanner(containerId, type, message) {
    const el = document.getElementById(containerId);
    if (!el) return;
    el.className = "alert alert-" + type;
    el.textContent = message;
    el.classList.remove("hidden");
}

function clearBanner(containerId) {
    const el = document.getElementById(containerId);
    if (!el) return;
    el.className = "alert hidden";
    el.textContent = "";
}

function showLoading(containerId, text = "Loading data from REST API...") {
    showBanner(containerId, "info", text);
}

function isLoggedIn() {
    return Boolean(ApiClient.getToken() && ApiClient.getUser());
}

function getCurrentUser() {
    return ApiClient.getUser();
}

function isAdmin() {
    const u = getCurrentUser();
    return u && u.role === "ADMIN";
}

function isManagerOrAdmin() {
    const u = getCurrentUser();
    return u && (u.role === "ADMIN" || u.role === "MANAGER");
}

function renderStars(rating) {
    const num = Math.round(Number(rating) || 0);
    const full = "★".repeat(Math.max(0, Math.min(5, num)));
    const empty = "☆".repeat(Math.max(0, 5 - Math.max(0, Math.min(5, num))));
    return full + empty;
}

function statusBadgeHtml(status) {
    const s = String(status || "").toUpperCase();
    const cls = s === "CONFIRMED" ? "badge-confirmed" : s === "CANCELLED" ? "badge-cancelled" : "badge-pending";
    return `<span class="badge ${cls}">${escapeHtml(s)}</span>`;
}

function formatDateTime(isoStr) {
    if (!isoStr) return "-";
    const d = new Date(isoStr);
    if (Number.isNaN(d.getTime())) return escapeHtml(isoStr);
    return d.toLocaleString();
}

function renderHeader(activePage) {
    const header = document.getElementById("app-header");
    if (!header) return;

    const user = getCurrentUser();
    const navItems = [
        { key: "index", href: "index.html", label: "Home" },
        { key: "restaurants", href: "restaurants.html", label: "Restaurants" },
        { key: "menu", href: "menu.html", label: "Menus" },
        { key: "reservations", href: "reservations.html", label: "Reservations" },
        { key: "reviews", href: "reviews.html", label: "Reviews" }
    ];

    if (user) {
        navItems.push({ key: "dashboard", href: "dashboard.html", label: "Dashboard" });
    }

    const linksHtml = navItems
        .map(item => `<a href="${item.href}" class="${activePage === item.key ? "active" : ""}">${item.label}</a>`)
        .join("");

    const authHtml = user
        ? `<div class="nav-user">
                <a href="profile.html" class="nav-user-link ${activePage === "profile" ? "active" : ""}">
                    <span>${escapeHtml(user.fullName)}</span>
                    <span class="badge badge-role">${escapeHtml(user.role)}</span>
                </a>
                <button type="button" id="logout-btn" class="btn btn-outline-light btn-sm">Logout</button>
           </div>`
        : `<a href="login.html" class="${activePage === "login" ? "active" : ""}">Login</a>
           <a href="register.html" class="nav-cta ${activePage === "register" ? "active" : ""}">Register</a>`;

    header.innerHTML = `
        <div class="nav-container">
            <a href="index.html" class="brand">RestaurantHub</a>
            <button type="button" id="nav-toggle-btn" class="nav-toggle" aria-label="Toggle navigation">Menu</button>
            <nav id="main-nav" class="nav-links">
                <div class="nav-group">${linksHtml}</div>
                <div class="nav-auth">${authHtml}</div>
            </nav>
        </div>
    `;

    const toggleBtn = document.getElementById("nav-toggle-btn");
    const nav = document.getElementById("main-nav");
    if (toggleBtn && nav) {
        toggleBtn.addEventListener("click", () => nav.classList.toggle("open"));
    }

    const logoutBtn = document.getElementById("logout-btn");
    if (logoutBtn) {
        logoutBtn.addEventListener("click", async () => {
            try {
                await ApiClient.logout();
            } catch (e) {
                // Ignore if token already expired
            } finally {
                ApiClient.clearSession();
                window.location.href = "login.html";
            }
        });
    }
}

function renderFooter() {
    const footer = document.getElementById("app-footer");
    if (!footer) return;
    footer.innerHTML = `<p>2026 Restaurant Management System &bull; <a href="images/CREDITS.txt">Photo credits</a></p>`;
}

/* ---------------- 1. Landing Page (index.html) ---------------- */

// The API has no image field, so pick a photo from the restaurant's name and description.
// The first match wins, so more specific cuisines come first.
const RESTAURANT_PHOTOS = [
    { file: "ethiopian", words: /\b(ethiopian|habesha|abyssinia|injera|doro|tibs|kitfo|shiro)\b/i },
    { file: "fish", words: /\b(fish|seafood|salmon|tilapia|sushi)\b/i },
    { file: "pasta", words: /\b(pasta|italian|spaghetti|lasagna)\b/i },
    { file: "pizza", words: /\b(pizza|pizzeria|flatbreads?)\b/i },
    { file: "grill", words: /\b(grill|grilled|steaks?|bbq|barbecue|burgers?|meat|ribs)\b/i },
    { file: "salad", words: /\b(salads?|vegan|vegetarian|healthy)\b/i },
    { file: "coffee", words: /\b(coffee|cafe|café|bakery|breakfast)(?!\w)/i }
];

function restaurantPhoto(restaurant) {
    const text = `${restaurant.name || ""} ${restaurant.description || ""}`;
    const match = RESTAURANT_PHOTOS.find(photo => photo.words.test(text));
    return `images/food/${match ? match.file : "dining"}.jpg`;
}

function ratingSummaryHtml(restaurant) {
    const count = Number(restaurant.reviewCount) || 0;
    if (!count) return "No reviews yet";
    const average = Number(restaurant.averageRating || 0).toFixed(1);
    return `<span class="rating-stars" aria-hidden="true">★</span> <strong>${average}</strong> (${count} ${count === 1 ? "review" : "reviews"})`;
}

function formatReviewDate(isoStr) {
    const d = new Date(isoStr);
    if (!isoStr || Number.isNaN(d.getTime())) return "-";
    return d.toLocaleDateString(undefined, { year: "numeric", month: "short", day: "numeric" });
}

function initHomePage() {
    const listEl = document.getElementById("home-restaurants-list");
    const reviewsEl = document.getElementById("home-recent-reviews");
    const searchForm = document.getElementById("home-search-form");
    const searchInput = document.getElementById("home-search-input");

    async function loadHomeRestaurants(search = "") {
        showLoading("home-status", "Loading restaurants...");
        try {
            const restaurants = await ApiClient.getRestaurants(search);
            clearBanner("home-status");

            if (!restaurants.length) {
                listEl.innerHTML = `<div class="empty-state">No restaurants matched your search.</div>`;
                return;
            }

            listEl.innerHTML = restaurants.map(r => `
                <article class="place-card">
                    <div class="place-photo">
                        <img src="${restaurantPhoto(r)}" alt="" width="800" height="533" loading="lazy">
                    </div>
                    <div class="place-body">
                        <h3>${escapeHtml(r.name)}</h3>
                        <a class="place-rating" href="reviews.html?restaurantId=${r.id}">${ratingSummaryHtml(r)}</a>
                        <p class="place-description">${escapeHtml(r.description || "Fresh seasonal dining.")}</p>
                        <dl class="place-details">
                            <div><dt>Address</dt><dd>${escapeHtml(r.address)}</dd></div>
                            <div><dt>Hours</dt><dd>${escapeHtml(r.openingTime)} – ${escapeHtml(r.closingTime)}</dd></div>
                            <div><dt>Phone</dt><dd>${escapeHtml(r.phone)}</dd></div>
                        </dl>
                        <div class="place-actions">
                            <a class="btn btn-primary" href="reservations.html?restaurantId=${r.id}">Reserve Table</a>
                            <a class="btn btn-secondary" href="menu.html?restaurantId=${r.id}">View Menu</a>
                        </div>
                    </div>
                </article>
            `).join("");
        } catch (err) {
            showBanner("home-status", "error", err.message);
            listEl.innerHTML = "";
        }
    }

    async function loadRecentReviews() {
        if (!reviewsEl) return;
        try {
            const reviews = await ApiClient.getRecentReviews();
            if (!reviews.length) {
                reviewsEl.innerHTML = `<div class="empty-state">No customer reviews yet.</div>`;
                return;
            }
            reviewsEl.innerHTML = reviews.slice(0, 3).map(rv => `
                <figure class="guest-review">
                    <div class="rating-stars" role="img" aria-label="${Number(rv.rating) || 0} out of 5 stars">${renderStars(rv.rating)}</div>
                    <blockquote>“${escapeHtml(rv.comment)}”</blockquote>
                    <figcaption>
                        <strong>${escapeHtml(rv.userName)}</strong>
                        <span><a href="reviews.html?restaurantId=${rv.restaurantId}">${escapeHtml(rv.restaurantName)}</a>, ${formatReviewDate(rv.createdAt)}</span>
                    </figcaption>
                </figure>
            `).join("");
        } catch (err) {
            reviewsEl.innerHTML = `<div class="empty-state">Could not load recent reviews.</div>`;
        }
    }

    if (searchForm) {
        searchForm.addEventListener("submit", (e) => {
            e.preventDefault();
            loadHomeRestaurants(searchInput.value.trim());
        });
    }

    loadHomeRestaurants();
    loadRecentReviews();
}

/* ---------------- 2. Login Page (login.html) ---------------- */

function initLoginPage() {
    if (isLoggedIn()) {
        window.location.href = "dashboard.html";
        return;
    }

    const form = document.getElementById("login-form");
    const emailInput = document.getElementById("login-email");
    const passwordInput = document.getElementById("login-password");

    if (getQueryParam("expired") === "1") {
        showBanner("login-status", "info", "Your session has expired. Please sign in again.");
    }

    document.querySelectorAll("[data-demo-email]").forEach(btn => {
        btn.addEventListener("click", () => {
            emailInput.value = btn.dataset.demoEmail;
            passwordInput.value = btn.dataset.demoPass;
        });
    });

    form.addEventListener("submit", async (e) => {
        e.preventDefault();
        clearBanner("login-status");

        const email = emailInput.value.trim();
        const password = passwordInput.value;

        if (!email || !password) {
            showBanner("login-status", "error", "Please enter both email and password.");
            return;
        }

        showLoading("login-status", "Signing in...");
        try {
            const res = await ApiClient.login({ email, password });
            ApiClient.setSession(res.token, res.user);
            showBanner("login-status", "success", "Login successful! Redirecting...");
            const rawRedirect = getQueryParam("redirect") || "";
            const safeRedirect = /^[a-zA-Z0-9_-]+\.html(\?[a-zA-Z0-9_=&-]+)?$/.test(rawRedirect)
                ? rawRedirect
                : "dashboard.html";
            setTimeout(() => {
                window.location.href = safeRedirect;
            }, 400);
        } catch (err) {
            showBanner("login-status", "error", err.message);
        }
    });
}

/* ---------------- 3. Register Page (register.html) ---------------- */

function initRegisterPage() {
    if (isLoggedIn()) {
        window.location.href = "dashboard.html";
        return;
    }

    const form = document.getElementById("register-form");
    const fullNameInput = document.getElementById("reg-fullname");
    const emailInput = document.getElementById("reg-email");
    const passwordInput = document.getElementById("reg-password");
    const confirmInput = document.getElementById("reg-confirm-password");

    form.addEventListener("submit", async (e) => {
        e.preventDefault();
        clearBanner("register-status");

        const fullName = fullNameInput.value.trim();
        const email = emailInput.value.trim();
        const password = passwordInput.value;
        const confirm = confirmInput.value;

        if (fullName.length < 2) {
            showBanner("register-status", "error", "Full name must be at least 2 characters.");
            return;
        }
        if (!email.includes("@")) {
            showBanner("register-status", "error", "Please enter a valid email address.");
            return;
        }
        if (password.length < 6) {
            showBanner("register-status", "error", "Password must be at least 6 characters.");
            return;
        }
        if (password !== confirm) {
            showBanner("register-status", "error", "Passwords do not match.");
            return;
        }

        showLoading("register-status", "Creating your customer account...");
        try {
            const res = await ApiClient.register({ fullName, email, password });
            ApiClient.setSession(res.token, res.user);
            showBanner("register-status", "success", "Account created successfully! Redirecting to dashboard...");
            setTimeout(() => {
                window.location.href = "dashboard.html";
            }, 500);
        } catch (err) {
            showBanner("register-status", "error", err.message);
        }
    });
}

/* ---------------- 4. Dashboard Page (dashboard.html) ---------------- */

async function initDashboardPage() {
    if (!isLoggedIn()) {
        window.location.href = "login.html?redirect=dashboard.html";
        return;
    }

    const user = getCurrentUser();
    const welcomeEl = document.getElementById("dashboard-welcome");
    welcomeEl.innerHTML = `
        <h1>Welcome, ${escapeHtml(user.fullName)}</h1>
        <p class="page-subtitle">Signed in as <strong>${escapeHtml(user.email)}</strong> &bull; Role: <span class="badge badge-role">${escapeHtml(user.role)}</span></p>
    `;

    const adminStatsSection = document.getElementById("admin-stats-section");
    const custSummarySection = document.getElementById("customer-summary-section");
    const adminUsersSection = document.getElementById("admin-users-section");
    const recentTbody = document.getElementById("recent-reservations-tbody");

    showLoading("dashboard-status", "Loading dashboard data...");

    try {
        if (isManagerOrAdmin()) {
            adminStatsSection.classList.remove("hidden");
            await refreshAdminStats();
        } else {
            custSummarySection.classList.remove("hidden");
        }

        await refreshRecentReservations();

        if (isAdmin()) {
            adminUsersSection.classList.remove("hidden");
            setupAdminUsersPanel();
        }

        clearBanner("dashboard-status");
    } catch (err) {
        showBanner("dashboard-status", "error", err.message);
    }

    async function refreshAdminStats() {
        const stats = await ApiClient.getStatistics();
        document.getElementById("stat-total-users").textContent = stats.totalUsers;
        document.getElementById("stat-total-restaurants").textContent = stats.totalRestaurants;
        document.getElementById("stat-total-reservations").textContent = stats.totalReservations;
        document.getElementById("stat-pending-reservations").textContent = stats.pendingReservations;
        document.getElementById("stat-confirmed-reservations").textContent = stats.confirmedReservations;
        document.getElementById("stat-cancelled-reservations").textContent = stats.cancelledReservations;
        const reviewsEl = document.getElementById("stat-total-reviews");
        if (reviewsEl) reviewsEl.textContent = stats.totalReviews ?? 0;
    }

    async function refreshRecentReservations() {
        const reservations = await ApiClient.getReservations();
        if (!isManagerOrAdmin()) {
            document.getElementById("cust-stat-total").textContent = reservations.length;
            document.getElementById("cust-stat-pending").textContent = reservations.filter(r => r.status === "PENDING").length;
            document.getElementById("cust-stat-confirmed").textContent = reservations.filter(r => r.status === "CONFIRMED").length;
            document.getElementById("cust-stat-cancelled").textContent = reservations.filter(r => r.status === "CANCELLED").length;
        }

        if (!reservations.length) {
            recentTbody.innerHTML = `<tr><td colspan="6" class="empty-state">No reservations found.</td></tr>`;
        } else {
            recentTbody.innerHTML = reservations.slice(0, 8).map(r => `
                <tr>
                    <td>#${r.id}</td>
                    <td>${escapeHtml(r.customerName)}</td>
                    <td>${escapeHtml(r.restaurantName)}</td>
                    <td>${escapeHtml(r.reservationDate)} ${escapeHtml(r.reservationTime)}</td>
                    <td>${r.numberOfGuests}</td>
                    <td>${statusBadgeHtml(r.status)}</td>
                </tr>
            `).join("");
        }
    }

    function setupAdminUsersPanel() {
        const tbody = document.getElementById("users-tbody");
        const form = document.getElementById("user-form");
        const formTitle = document.getElementById("user-form-title");
        const editIdInput = document.getElementById("user-edit-id");
        const fullNameInput = document.getElementById("user-fullname");
        const emailInput = document.getElementById("user-email");
        const passwordGroup = document.getElementById("user-password-group");
        const passwordInput = document.getElementById("user-password");
        const roleSelect = document.getElementById("user-role");
        const cancelBtn = document.getElementById("user-cancel-edit");

        let cachedUsers = [];

        function resetUserForm() {
            editIdInput.value = "";
            form.reset();
            formTitle.textContent = "Create New User";
            emailInput.disabled = false;
            passwordGroup.classList.remove("hidden");
            passwordInput.required = true;
            cancelBtn.classList.add("hidden");
        }

        async function loadUsers() {
            try {
                cachedUsers = await ApiClient.getUsers();
                tbody.innerHTML = cachedUsers.map(u => `
                    <tr>
                        <td>#${u.id}</td>
                        <td>${escapeHtml(u.fullName)}</td>
                        <td>${escapeHtml(u.email)}</td>
                        <td><span class="badge badge-role">${escapeHtml(u.role)}</span></td>
                        <td>${formatDateTime(u.createdAt)}</td>
                        <td>
                            <div class="table-actions">
                                <button type="button" class="btn btn-secondary btn-sm" data-edit-user="${u.id}">Edit</button>
                                <button type="button" class="btn btn-danger btn-sm" data-delete-user="${u.id}">Delete</button>
                            </div>
                        </td>
                    </tr>
                `).join("");
            } catch (err) {
                showBanner("dashboard-status", "error", err.message);
            }
        }

        tbody.addEventListener("click", async (e) => {
            const editId = e.target.dataset.editUser;
            const deleteId = e.target.dataset.deleteUser;

            if (editId) {
                const u = cachedUsers.find(item => String(item.id) === editId);
                if (!u) return;
                editIdInput.value = u.id;
                fullNameInput.value = u.fullName;
                emailInput.value = u.email;
                emailInput.disabled = true;
                passwordGroup.classList.add("hidden");
                passwordInput.required = false;
                roleSelect.value = u.role;
                formTitle.textContent = "Update User #" + u.id;
                cancelBtn.classList.remove("hidden");
                fullNameInput.focus();
            }

            if (deleteId) {
                if (!window.confirm("Are you sure you want to delete user #" + deleteId + "?")) return;
                try {
                    await ApiClient.deleteUser(deleteId);
                    showBanner("dashboard-status", "success", "User deleted successfully.");
                    await loadUsers();
                    await refreshAdminStats();
                    await refreshRecentReservations();
                } catch (err) {
                    showBanner("dashboard-status", "error", err.message);
                }
            }
        });

        cancelBtn.addEventListener("click", resetUserForm);

        form.addEventListener("submit", async (e) => {
            e.preventDefault();
            const editId = editIdInput.value;
            const fullName = fullNameInput.value.trim();
            const email = emailInput.value.trim();
            const password = passwordInput.value;
            const role = roleSelect.value;

            try {
                if (editId) {
                    await ApiClient.updateUser(editId, { fullName, role });
                    showBanner("dashboard-status", "success", "User updated successfully.");
                } else {
                    if (password.length < 6) {
                        showBanner("dashboard-status", "error", "Password must be at least 6 characters.");
                        return;
                    }
                    await ApiClient.createUser({ fullName, email, password, role });
                    showBanner("dashboard-status", "success", "User created successfully.");
                }
                resetUserForm();
                await loadUsers();
                await refreshAdminStats();
            } catch (err) {
                showBanner("dashboard-status", "error", err.message);
            }
        });

        loadUsers();
    }
}

/* ---------------- 4b. User Profile Management (profile.html) ---------------- */

async function initProfilePage() {
    if (!isLoggedIn()) {
        window.location.href = "login.html?redirect=profile.html";
        return;
    }

    const headingEl = document.getElementById("profile-heading");
    const memberSinceEl = document.getElementById("profile-member-since");
    const detailsForm = document.getElementById("profile-details-form");
    const fullNameInput = document.getElementById("prof-fullname");
    const phoneInput = document.getElementById("prof-phone");
    const addressInput = document.getElementById("prof-address");
    const currentEmailInput = document.getElementById("prof-current-email");
    const bioInput = document.getElementById("prof-bio");

    const emailForm = document.getElementById("profile-email-form");
    const newEmailInput = document.getElementById("prof-new-email");
    const emailPwdInput = document.getElementById("prof-email-password");

    const pwdForm = document.getElementById("profile-password-form");
    const currentPwdInput = document.getElementById("prof-pwd-current");
    const newPwdInput = document.getElementById("prof-pwd-new");
    const confirmPwdInput = document.getElementById("prof-pwd-confirm");

    const deleteForm = document.getElementById("profile-delete-form");
    const deletePwdInput = document.getElementById("prof-delete-password");

    function renderProfileFields(user) {
        headingEl.innerHTML = `
            <h1>${escapeHtml(user.fullName)}</h1>
            <p class="page-subtitle">
                ${escapeHtml(user.email)} &bull; <span class="badge badge-role">${escapeHtml(user.role)}</span>
            </p>
        `;
        fullNameInput.value = user.fullName || "";
        phoneInput.value = user.phone || "";
        addressInput.value = user.address || "";
        currentEmailInput.value = user.email || "";
        bioInput.value = user.bio || "";
        memberSinceEl.textContent = user.createdAt ? "Member since " + formatDateTime(user.createdAt) : "";
    }

    showLoading("profile-status", "Loading your profile...");
    try {
        const [me, summary] = await Promise.all([
            ApiClient.getMe(),
            ApiClient.getProfileSummary()
        ]);
        ApiClient.setSession(ApiClient.getToken(), me);
        renderHeader("profile");
        renderProfileFields(me);

        document.getElementById("prof-stat-role").textContent = summary.role || me.role;
        document.getElementById("prof-stat-total-res").textContent = summary.totalReservations ?? 0;
        document.getElementById("prof-stat-confirmed-res").textContent = summary.confirmedReservations ?? 0;
        document.getElementById("prof-stat-pending-res").textContent = summary.pendingReservations ?? 0;
        document.getElementById("prof-stat-reviews").textContent = summary.totalReviews ?? 0;
        clearBanner("profile-status");
    } catch (err) {
        showBanner("profile-status", "error", err.message);
    }

    detailsForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        clearBanner("profile-status");

        const fullName = fullNameInput.value.trim();
        const phone = phoneInput.value.trim();
        const address = addressInput.value.trim();
        const bio = bioInput.value.trim();

        if (fullName.length < 2) {
            showBanner("profile-status", "error", "Full name must be at least 2 characters.");
            return;
        }

        try {
            const updated = await ApiClient.updateProfile({ fullName, phone, address, bio });
            ApiClient.setSession(ApiClient.getToken(), updated);
            renderHeader("profile");
            renderProfileFields(updated);
            showBanner("profile-status", "success", "Profile details saved successfully.");
        } catch (err) {
            showBanner("profile-status", "error", err.message);
        }
    });

    emailForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        clearBanner("profile-status");

        const newEmail = newEmailInput.value.trim();
        const currentPassword = emailPwdInput.value;

        try {
            const updated = await ApiClient.changeEmail({ newEmail, currentPassword });
            ApiClient.setSession(ApiClient.getToken(), updated);
            renderHeader("profile");
            renderProfileFields(updated);
            emailForm.reset();
            showBanner("profile-status", "success", "Email address updated successfully.");
        } catch (err) {
            showBanner("profile-status", "error", err.message);
        }
    });

    pwdForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        clearBanner("profile-status");

        const currentPassword = currentPwdInput.value;
        const newPassword = newPwdInput.value;
        const confirmPassword = confirmPwdInput.value;

        if (newPassword.length < 6) {
            showBanner("profile-status", "error", "New password must be at least 6 characters.");
            return;
        }
        if (newPassword !== confirmPassword) {
            showBanner("profile-status", "error", "New passwords do not match.");
            return;
        }

        try {
            await ApiClient.changePassword({ currentPassword, newPassword });
            pwdForm.reset();
            showBanner("profile-status", "success", "Password updated. Other active sessions have been signed out.");
        } catch (err) {
            showBanner("profile-status", "error", err.message);
        }
    });

    deleteForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        clearBanner("profile-status");

        const currentPassword = deletePwdInput.value;
        if (!window.confirm("Are you sure you want to permanently delete your account, reservations, and reviews?")) {
            return;
        }

        try {
            await ApiClient.deleteMyAccount({ currentPassword });
            ApiClient.clearSession();
            window.location.href = "index.html";
        } catch (err) {
            showBanner("profile-status", "error", err.message);
        }
    });
}

/* ---------------- 5. Restaurants Page (restaurants.html) ---------------- */

function initRestaurantsPage() {
    const canManage = isManagerOrAdmin();
    const formSection = document.getElementById("restaurant-form-section");
    if (canManage) {
        formSection.classList.remove("hidden");
    }

    const tbody = document.getElementById("restaurants-tbody");
    const form = document.getElementById("restaurant-form");
    const formTitle = document.getElementById("restaurant-form-title");
    const editIdInput = document.getElementById("rest-edit-id");
    const nameInput = document.getElementById("rest-name");
    const phoneInput = document.getElementById("rest-phone");
    const addressInput = document.getElementById("rest-address");
    const openInput = document.getElementById("rest-opening");
    const closeInput = document.getElementById("rest-closing");
    const descInput = document.getElementById("rest-description");
    const cancelBtn = document.getElementById("rest-cancel-edit");
    const searchForm = document.getElementById("restaurants-search-form");
    const searchInput = document.getElementById("restaurants-search-input");
    const clearSearchBtn = document.getElementById("restaurants-clear-search");

    let cachedRestaurants = [];

    function resetForm() {
        editIdInput.value = "";
        form.reset();
        formTitle.textContent = "Add New Restaurant";
        cancelBtn.classList.add("hidden");
    }

    async function loadRestaurants(search = "") {
        showLoading("restaurants-status", "Loading restaurants...");
        try {
            cachedRestaurants = await ApiClient.getRestaurants(search);
            clearBanner("restaurants-status");

            if (!cachedRestaurants.length) {
                tbody.innerHTML = `<tr><td colspan="7" class="empty-state">No restaurants found.</td></tr>`;
                return;
            }

            tbody.innerHTML = cachedRestaurants.map(r => `
                <tr>
                    <td>#${r.id}</td>
                    <td>
                        <strong>${escapeHtml(r.name)}</strong>
                        <div class="helper-text">${escapeHtml(r.description || "")}</div>
                    </td>
                    <td>${escapeHtml(r.address)}</td>
                    <td>${escapeHtml(r.phone)}</td>
                    <td>${escapeHtml(r.openingTime)} - ${escapeHtml(r.closingTime)}</td>
                    <td>
                        <span class="rating-stars">${renderStars(r.averageRating)}</span>
                        <div class="helper-text">${Number(r.averageRating || 0).toFixed(1)} (${r.reviewCount || 0})</div>
                    </td>
                    <td>
                        <div class="table-actions">
                            <a class="btn btn-secondary btn-sm" href="menu.html?restaurantId=${r.id}">Menu</a>
                            <a class="btn btn-secondary btn-sm" href="reservations.html?restaurantId=${r.id}">Book</a>
                            <a class="btn btn-secondary btn-sm" href="reviews.html?restaurantId=${r.id}">Reviews</a>
                            ${canManage ? `
                                <button type="button" class="btn btn-secondary btn-sm" data-edit-rest="${r.id}">Edit</button>
                                <button type="button" class="btn btn-danger btn-sm" data-delete-rest="${r.id}">Delete</button>
                            ` : ""}
                        </div>
                    </td>
                </tr>
            `).join("");
        } catch (err) {
            showBanner("restaurants-status", "error", err.message);
            tbody.innerHTML = "";
        }
    }

    if (canManage) {
        form.addEventListener("submit", async (e) => {
            e.preventDefault();
            clearBanner("restaurants-status");

            const payload = {
                name: nameInput.value.trim(),
                phone: phoneInput.value.trim(),
                address: addressInput.value.trim(),
                openingTime: openInput.value,
                closingTime: closeInput.value,
                description: descInput.value.trim()
            };

            if (!payload.name || !payload.phone || !payload.address || !payload.openingTime || !payload.closingTime) {
                showBanner("restaurants-status", "error", "Please fill in all required restaurant fields.");
                return;
            }
            if (payload.openingTime === payload.closingTime) {
                showBanner("restaurants-status", "error", "Opening time and closing time cannot be identical.");
                return;
            }

            const editId = editIdInput.value;
            try {
                if (editId) {
                    await ApiClient.updateRestaurant(editId, payload);
                    showBanner("restaurants-status", "success", "Restaurant updated successfully.");
                } else {
                    await ApiClient.createRestaurant(payload);
                    showBanner("restaurants-status", "success", "Restaurant created successfully.");
                }
                resetForm();
                await loadRestaurants(searchInput.value.trim());
            } catch (err) {
                showBanner("restaurants-status", "error", err.message);
            }
        });

        cancelBtn.addEventListener("click", resetForm);

        tbody.addEventListener("click", async (e) => {
            const editId = e.target.dataset.editRest;
            const deleteId = e.target.dataset.deleteRest;

            if (editId) {
                const r = cachedRestaurants.find(item => String(item.id) === editId);
                if (!r) return;
                editIdInput.value = r.id;
                nameInput.value = r.name;
                phoneInput.value = r.phone;
                addressInput.value = r.address;
                openInput.value = r.openingTime;
                closeInput.value = r.closingTime;
                descInput.value = r.description || "";
                formTitle.textContent = "Update Restaurant #" + r.id;
                cancelBtn.classList.remove("hidden");
                formSection.scrollIntoView({ behavior: "smooth" });
            }

            if (deleteId) {
                if (!window.confirm("Delete restaurant #" + deleteId + "? This will also remove its categories, items, reservations, and reviews.")) {
                    return;
                }
                try {
                    await ApiClient.deleteRestaurant(deleteId);
                    showBanner("restaurants-status", "success", "Restaurant deleted successfully.");
                    if (editIdInput.value === deleteId) resetForm();
                    await loadRestaurants(searchInput.value.trim());
                } catch (err) {
                    showBanner("restaurants-status", "error", err.message);
                }
            }
        });
    }

    searchForm.addEventListener("submit", (e) => {
        e.preventDefault();
        loadRestaurants(searchInput.value.trim());
    });

    clearSearchBtn.addEventListener("click", () => {
        searchInput.value = "";
        loadRestaurants("");
    });

    loadRestaurants();
}

/* ---------------- 6. Menu Management Page (menu.html) ---------------- */

function initMenuPage() {
    const canManage = isManagerOrAdmin();
    const catFormSection = document.getElementById("category-form-section");
    const itemFormSection = document.getElementById("item-form-section");
    if (canManage) {
        catFormSection.classList.remove("hidden");
        itemFormSection.classList.remove("hidden");
    }

    const restSelect = document.getElementById("menu-restaurant-select");
    const catFilterSelect = document.getElementById("menu-category-filter");
    const categoriesTbody = document.getElementById("categories-tbody");
    const itemsTbody = document.getElementById("menu-items-tbody");

    const catForm = document.getElementById("category-form");
    const catFormTitle = document.getElementById("category-form-title");
    const catEditId = document.getElementById("cat-edit-id");
    const catNameInput = document.getElementById("cat-name");
    const catDescInput = document.getElementById("cat-description");
    const catCancelBtn = document.getElementById("cat-cancel-edit");

    const itemForm = document.getElementById("item-form");
    const itemFormTitle = document.getElementById("item-form-title");
    const itemEditId = document.getElementById("item-edit-id");
    const itemCatSelect = document.getElementById("item-category-select");
    const itemNameInput = document.getElementById("item-name");
    const itemPriceInput = document.getElementById("item-price");
    const itemAvailInput = document.getElementById("item-availability");
    const itemDescInput = document.getElementById("item-description");
    const itemCancelBtn = document.getElementById("item-cancel-edit");

    let categories = [];
    let currentItems = [];

    function resetCategoryForm() {
        catEditId.value = "";
        catForm.reset();
        catFormTitle.textContent = "Add Menu Category";
        catCancelBtn.classList.add("hidden");
    }

    function resetItemForm() {
        itemEditId.value = "";
        itemForm.reset();
        itemAvailInput.checked = true;
        itemFormTitle.textContent = "Add Menu Item";
        itemCancelBtn.classList.add("hidden");
    }

    async function loadRestaurants() {
        showLoading("menu-status", "Loading restaurants and menus...");
        try {
            const restaurants = await ApiClient.getRestaurants();
            if (!restaurants.length) {
                restSelect.innerHTML = `<option value="">No restaurants available</option>`;
                clearBanner("menu-status");
                return;
            }
            restSelect.innerHTML = restaurants
                .map(r => `<option value="${r.id}">${escapeHtml(r.name)}</option>`)
                .join("");

            const requestedId = getQueryParam("restaurantId");
            if (requestedId && restaurants.some(r => String(r.id) === requestedId)) {
                restSelect.value = requestedId;
            }
            await loadCategoriesAndItems();
        } catch (err) {
            showBanner("menu-status", "error", err.message);
        }
    }

    async function loadCategoriesAndItems() {
        const restaurantId = restSelect.value;
        if (!restaurantId) return;

        showLoading("menu-status", "Loading categories and dishes...");
        try {
            categories = await ApiClient.getCategories(restaurantId);

            if (!categories.length) {
                categoriesTbody.innerHTML = `<tr><td colspan="4" class="empty-state">No menu categories yet for this restaurant.</td></tr>`;
                catFilterSelect.innerHTML = `<option value="">No categories</option>`;
                itemCatSelect.innerHTML = `<option value="">Create a category first</option>`;
                itemsTbody.innerHTML = `<tr><td colspan="6" class="empty-state">Add a category before adding menu items.</td></tr>`;
                clearBanner("menu-status");
                return;
            }

            categoriesTbody.innerHTML = categories.map(c => `
                <tr>
                    <td>#${c.id}</td>
                    <td><strong>${escapeHtml(c.name)}</strong></td>
                    <td>${escapeHtml(c.description || "-")}</td>
                    <td>
                        <div class="table-actions">
                            <button type="button" class="btn btn-secondary btn-sm" data-view-cat="${c.id}">View Items</button>
                            ${canManage ? `
                                <button type="button" class="btn btn-secondary btn-sm" data-edit-cat="${c.id}">Edit</button>
                                <button type="button" class="btn btn-danger btn-sm" data-delete-cat="${c.id}">Delete</button>
                            ` : ""}
                        </div>
                    </td>
                </tr>
            `).join("");

            const previousFilter = catFilterSelect.value;
            catFilterSelect.innerHTML = `<option value="ALL">All Categories</option>` +
                categories.map(c => `<option value="${c.id}">${escapeHtml(c.name)}</option>`).join("");
            if (previousFilter && (previousFilter === "ALL" || categories.some(c => String(c.id) === previousFilter))) {
                catFilterSelect.value = previousFilter;
            }

            itemCatSelect.innerHTML = categories
                .map(c => `<option value="${c.id}">${escapeHtml(c.name)}</option>`)
                .join("");

            await loadItems();
            clearBanner("menu-status");
        } catch (err) {
            showBanner("menu-status", "error", err.message);
        }
    }

    async function loadItems() {
        const selectedCat = catFilterSelect.value;
        if (!categories.length) {
            currentItems = [];
            itemsTbody.innerHTML = `<tr><td colspan="6" class="empty-state">No menu items found.</td></tr>`;
            return;
        }

        try {
            if (!selectedCat || selectedCat === "ALL") {
                const menu = await ApiClient.getRestaurantMenu(restSelect.value);
                currentItems = menu.items || [];
            } else {
                currentItems = await ApiClient.getMenuItems(selectedCat);
            }

            if (!currentItems.length) {
                itemsTbody.innerHTML = `<tr><td colspan="6" class="empty-state">No menu items in this selection.</td></tr>`;
                return;
            }

            itemsTbody.innerHTML = currentItems.map(item => `
                <tr>
                    <td>#${item.id}</td>
                    <td>
                        <strong>${escapeHtml(item.name)}</strong>
                        <div class="helper-text">${escapeHtml(item.description || "")}</div>
                    </td>
                    <td>${escapeHtml(item.categoryName || "")}</td>
                    <td>$${Number(item.price).toFixed(2)}</td>
                    <td>
                        <span class="badge ${item.availability ? "badge-available" : "badge-unavailable"}">
                            ${item.availability ? "Available" : "Unavailable"}
                        </span>
                    </td>
                    <td>
                        ${canManage ? `
                            <div class="table-actions">
                                <button type="button" class="btn btn-secondary btn-sm"
                                        data-toggle-avail="${item.id}" data-next-avail="${!item.availability}">
                                    ${item.availability ? "Mark Unavailable" : "Mark Available"}
                                </button>
                                <button type="button" class="btn btn-secondary btn-sm" data-edit-item="${item.id}">Edit</button>
                                <button type="button" class="btn btn-danger btn-sm" data-delete-item="${item.id}">Delete</button>
                            </div>
                        ` : `<span class="helper-text">View only</span>`}
                    </td>
                </tr>
            `).join("");
        } catch (err) {
            showBanner("menu-status", "error", err.message);
        }
    }

    restSelect.addEventListener("change", () => {
        resetCategoryForm();
        resetItemForm();
        loadCategoriesAndItems();
    });

    catFilterSelect.addEventListener("change", loadItems);

    categoriesTbody.addEventListener("click", async (e) => {
        const viewId = e.target.dataset.viewCat;
        const editId = e.target.dataset.editCat;
        const deleteId = e.target.dataset.deleteCat;

        if (viewId) {
            catFilterSelect.value = viewId;
            await loadItems();
            return;
        }

        if (editId && canManage) {
            const cat = categories.find(c => String(c.id) === editId);
            if (!cat) return;
            catEditId.value = cat.id;
            catNameInput.value = cat.name;
            catDescInput.value = cat.description || "";
            catFormTitle.textContent = "Update Category #" + cat.id;
            catCancelBtn.classList.remove("hidden");
            catNameInput.focus();
        }

        if (deleteId && canManage) {
            if (!window.confirm("Delete category #" + deleteId + " and all menu items inside it?")) return;
            try {
                await ApiClient.deleteCategory(deleteId);
                showBanner("menu-status", "success", "Category deleted successfully.");
                resetCategoryForm();
                await loadCategoriesAndItems();
            } catch (err) {
                showBanner("menu-status", "error", err.message);
            }
        }
    });

    if (canManage) {
        catCancelBtn.addEventListener("click", resetCategoryForm);
        itemCancelBtn.addEventListener("click", resetItemForm);

        catForm.addEventListener("submit", async (e) => {
            e.preventDefault();
            clearBanner("menu-status");
            const restaurantId = Number(restSelect.value);
            const name = catNameInput.value.trim();
            const description = catDescInput.value.trim();

            if (!restaurantId || !name) {
                showBanner("menu-status", "error", "Restaurant and category name are required.");
                return;
            }

            try {
                if (catEditId.value) {
                    await ApiClient.updateCategory(catEditId.value, { restaurantId, name, description });
                    showBanner("menu-status", "success", "Category updated successfully.");
                } else {
                    await ApiClient.createCategory({ restaurantId, name, description });
                    showBanner("menu-status", "success", "Category created successfully.");
                }
                resetCategoryForm();
                await loadCategoriesAndItems();
            } catch (err) {
                showBanner("menu-status", "error", err.message);
            }
        });

        itemForm.addEventListener("submit", async (e) => {
            e.preventDefault();
            clearBanner("menu-status");

            const categoryId = Number(itemCatSelect.value);
            const name = itemNameInput.value.trim();
            const price = Number(itemPriceInput.value);
            const availability = itemAvailInput.checked;
            const description = itemDescInput.value.trim();

            if (!categoryId) {
                showBanner("menu-status", "error", "Please create and select a menu category first.");
                return;
            }
            if (!name || Number.isNaN(price) || price <= 0) {
                showBanner("menu-status", "error", "Item name and a positive price are required.");
                return;
            }

            try {
                if (itemEditId.value) {
                    await ApiClient.updateMenuItem(itemEditId.value, {
                        categoryId,
                        name,
                        description,
                        price,
                        availability
                    });
                    showBanner("menu-status", "success", "Menu item updated successfully.");
                } else {
                    await ApiClient.createMenuItem({
                        categoryId,
                        name,
                        description,
                        price,
                        availability
                    });
                    showBanner("menu-status", "success", "Menu item added successfully.");
                }
                resetItemForm();
                await loadItems();
            } catch (err) {
                showBanner("menu-status", "error", err.message);
            }
        });

        itemsTbody.addEventListener("click", async (e) => {
            const toggleId = e.target.dataset.toggleAvail;
            const editId = e.target.dataset.editItem;
            const deleteId = e.target.dataset.deleteItem;

            if (toggleId) {
                const nextAvail = e.target.dataset.nextAvail === "true";
                try {
                    await ApiClient.updateMenuItemAvailability(toggleId, nextAvail);
                    showBanner("menu-status", "success", "Menu item availability updated.");
                    await loadItems();
                } catch (err) {
                    showBanner("menu-status", "error", err.message);
                }
                return;
            }

            if (editId) {
                const item = currentItems.find(i => String(i.id) === editId);
                if (!item) return;
                itemEditId.value = item.id;
                itemCatSelect.value = item.categoryId;
                itemNameInput.value = item.name;
                itemPriceInput.value = Number(item.price).toFixed(2);
                itemAvailInput.checked = Boolean(item.availability);
                itemDescInput.value = item.description || "";
                itemFormTitle.textContent = "Update Menu Item #" + item.id;
                itemCancelBtn.classList.remove("hidden");
                itemNameInput.focus();
                return;
            }

            if (deleteId) {
                if (!window.confirm("Delete menu item #" + deleteId + "?")) return;
                try {
                    await ApiClient.deleteMenuItem(deleteId);
                    showBanner("menu-status", "success", "Menu item deleted successfully.");
                    if (itemEditId.value === deleteId) resetItemForm();
                    await loadItems();
                } catch (err) {
                    showBanner("menu-status", "error", err.message);
                }
            }
        });
    }

    loadRestaurants();
}

/* ---------------- 7. Reservations & Booking History (reservations.html) ---------------- */

function initReservationsPage() {
    const authPrompt = document.getElementById("reservations-auth-prompt");
    const workspace = document.getElementById("reservations-workspace");

    if (!isLoggedIn()) {
        authPrompt.classList.remove("hidden");
        return;
    }

    workspace.classList.remove("hidden");

    const canManage = isManagerOrAdmin();
    const form = document.getElementById("reservation-form");
    const restSelect = document.getElementById("res-restaurant-select");
    const hoursHint = document.getElementById("res-hours-hint");
    const dateInput = document.getElementById("res-date");
    const timeInput = document.getElementById("res-time");
    const guestsInput = document.getElementById("res-guests");

    const filterStatus = document.getElementById("res-filter-status");
    const filterRestaurant = document.getElementById("res-filter-restaurant");
    const tbody = document.getElementById("reservations-tbody");

    let restaurants = [];

    const today = new Date();
    const todayStr = today.toLocaleDateString("en-CA");
    dateInput.min = todayStr;
    if (!dateInput.value) {
        const tomorrow = new Date(today.getTime() + 86400000);
        dateInput.value = tomorrow.toLocaleDateString("en-CA");
    }

    function updateHoursHint() {
        const r = restaurants.find(item => String(item.id) === restSelect.value);
        hoursHint.textContent = r
            ? `Operating hours: ${r.openingTime} - ${r.closingTime}`
            : "";
    }

    async function loadRestaurantsDropdown() {
        try {
            restaurants = await ApiClient.getRestaurants();
            if (!restaurants.length) {
                restSelect.innerHTML = `<option value="">No restaurants available</option>`;
                return;
            }
            const opts = restaurants
                .map(r => `<option value="${r.id}">${escapeHtml(r.name)}</option>`)
                .join("");
            restSelect.innerHTML = opts;
            filterRestaurant.innerHTML = `<option value="">All Restaurants</option>` + opts;

            const requestedId = getQueryParam("restaurantId");
            if (requestedId && restaurants.some(r => String(r.id) === requestedId)) {
                restSelect.value = requestedId;
            }
            updateHoursHint();
        } catch (err) {
            showBanner("reservations-status", "error", err.message);
        }
    }

    async function loadReservations() {
        showLoading("reservations-status", "Loading reservations...");
        try {
            const list = await ApiClient.getReservations({
                status: filterStatus.value,
                restaurantId: filterRestaurant.value
            });
            clearBanner("reservations-status");

            if (!list.length) {
                tbody.innerHTML = `<tr><td colspan="8" class="empty-state">No reservations match the selected filters.</td></tr>`;
                return;
            }

            tbody.innerHTML = list.map(r => {
                const actionButtons = [];
                const resDateTime = new Date(`${r.reservationDate}T${r.reservationTime}`);
                const isPast = !Number.isNaN(resDateTime.getTime()) && resDateTime < new Date();
                if (canManage) {
                    if (r.status === "PENDING") {
                        actionButtons.push(`<button type="button" class="btn btn-success btn-sm" data-res-status="${r.id}" data-status="CONFIRMED">Confirm</button>`);
                    }
                    if (r.status !== "CANCELLED") {
                        actionButtons.push(`<button type="button" class="btn btn-secondary btn-sm" data-res-status="${r.id}" data-status="CANCELLED">Reject / Cancel</button>`);
                    }
                    actionButtons.push(`<button type="button" class="btn btn-danger btn-sm" data-res-delete="${r.id}">Delete</button>`);
                } else {
                    if (r.status !== "CANCELLED" && !isPast) {
                        actionButtons.push(`<button type="button" class="btn btn-danger btn-sm" data-res-status="${r.id}" data-status="CANCELLED">Cancel</button>`);
                    } else if (r.status === "CANCELLED") {
                        actionButtons.push(`<span class="helper-text">Cancelled</span>`);
                    } else {
                        actionButtons.push(`<span class="helper-text">Completed</span>`);
                    }
                }

                return `
                    <tr>
                        <td>#${r.id}</td>
                        <td>
                            <strong>${escapeHtml(r.customerName)}</strong>
                            <div class="helper-text">${escapeHtml(r.customerEmail || "")}</div>
                        </td>
                        <td>${escapeHtml(r.restaurantName)}</td>
                        <td>${escapeHtml(r.reservationDate)}</td>
                        <td>${escapeHtml(r.reservationTime)}</td>
                        <td>${r.numberOfGuests}</td>
                        <td>${statusBadgeHtml(r.status)}</td>
                        <td><div class="table-actions">${actionButtons.join("")}</div></td>
                    </tr>
                `;
            }).join("");
        } catch (err) {
            showBanner("reservations-status", "error", err.message);
        }
    }

    restSelect.addEventListener("change", updateHoursHint);
    filterStatus.addEventListener("change", loadReservations);
    filterRestaurant.addEventListener("change", loadReservations);

    form.addEventListener("submit", async (e) => {
        e.preventDefault();
        clearBanner("reservations-status");

        const restaurantId = Number(restSelect.value);
        const reservationDate = dateInput.value;
        const reservationTime = timeInput.value;
        const numberOfGuests = Number(guestsInput.value);

        if (!restaurantId || !reservationDate || !reservationTime) {
            showBanner("reservations-status", "error", "Restaurant, date, and time are required.");
            return;
        }
        if (Number.isNaN(numberOfGuests) || numberOfGuests < 1 || numberOfGuests > 50) {
            showBanner("reservations-status", "error", "Number of guests must be between 1 and 50.");
            return;
        }

        try {
            await ApiClient.createReservation({
                restaurantId,
                reservationDate,
                reservationTime,
                numberOfGuests
            });
            showBanner("reservations-status", "success", "Reservation submitted! Status is PENDING.");
            await loadReservations();
        } catch (err) {
            showBanner("reservations-status", "error", err.message);
        }
    });

    tbody.addEventListener("click", async (e) => {
        const resId = e.target.dataset.resStatus;
        const deleteId = e.target.dataset.resDelete;

        if (resId) {
            const nextStatus = e.target.dataset.status;
            const label = nextStatus === "CONFIRMED" ? "confirm" : "cancel";
            if (!window.confirm(`Are you sure you want to ${label} reservation #${resId}?`)) return;
            try {
                await ApiClient.updateReservationStatus(resId, nextStatus);
                showBanner("reservations-status", "success", `Reservation #${resId} marked as ${nextStatus}.`);
                await loadReservations();
            } catch (err) {
                showBanner("reservations-status", "error", err.message);
            }
            return;
        }

        if (deleteId) {
            if (!window.confirm(`Permanently delete reservation #${deleteId}?`)) return;
            try {
                await ApiClient.deleteReservation(deleteId);
                showBanner("reservations-status", "success", `Reservation #${deleteId} deleted.`);
                await loadReservations();
            } catch (err) {
                showBanner("reservations-status", "error", err.message);
            }
        }
    });

    loadRestaurantsDropdown().then(loadReservations);
}

/* ---------------- 8. Ratings & Reviews Page (reviews.html) ---------------- */

function initReviewsPage() {
    const restSelect = document.getElementById("reviews-restaurant-select");
    const restNameEl = document.getElementById("reviews-rest-name");
    const avgRatingEl = document.getElementById("reviews-avg-rating");
    const starsEl = document.getElementById("reviews-stars");
    const countEl = document.getElementById("reviews-count");
    const reviewsTbody = document.getElementById("reviews-list-tbody");

    const reviewAuthPrompt = document.getElementById("review-auth-prompt");
    const reviewForm = document.getElementById("review-form");
    const editIdInput = document.getElementById("rev-edit-id");
    const ratingSelect = document.getElementById("rev-rating");
    const commentInput = document.getElementById("rev-comment");
    const submitBtn = document.getElementById("rev-submit-btn");
    const cancelEditBtn = document.getElementById("rev-cancel-edit");

    let cachedReviews = [];

    function resetReviewForm() {
        editIdInput.value = "";
        ratingSelect.value = "5";
        commentInput.value = "";
        if (submitBtn) submitBtn.textContent = "Submit Review";
        if (cancelEditBtn) cancelEditBtn.classList.add("hidden");
    }

    if (isLoggedIn()) {
        reviewForm.classList.remove("hidden");
    } else {
        reviewAuthPrompt.classList.remove("hidden");
    }

    async function loadRestaurants() {
        showLoading("reviews-status", "Loading restaurants...");
        try {
            const restaurants = await ApiClient.getRestaurants();
            if (!restaurants.length) {
                restSelect.innerHTML = `<option value="">No restaurants available</option>`;
                clearBanner("reviews-status");
                return;
            }
            restSelect.innerHTML = restaurants
                .map(r => `<option value="${r.id}">${escapeHtml(r.name)}</option>`)
                .join("");

            const requestedId = getQueryParam("restaurantId");
            if (requestedId && restaurants.some(r => String(r.id) === requestedId)) {
                restSelect.value = requestedId;
            }
            await loadReviews();
        } catch (err) {
            showBanner("reviews-status", "error", err.message);
        }
    }

    async function loadReviews() {
        const restaurantId = restSelect.value;
        if (!restaurantId) return;

        showLoading("reviews-status", "Loading reviews...");
        try {
            const data = await ApiClient.getRestaurantReviews(restaurantId);
            clearBanner("reviews-status");

            restNameEl.textContent = data.restaurantName || "Restaurant";
            avgRatingEl.textContent = Number(data.averageRating || 0).toFixed(1) + " / 5.0";
            starsEl.textContent = renderStars(data.averageRating);
            countEl.textContent = (data.reviewCount || 0) + " review(s)";

            cachedReviews = data.reviews || [];
            if (!cachedReviews.length) {
                reviewsTbody.innerHTML = `<tr><td colspan="5" class="empty-state">No reviews yet for this restaurant. Be the first to review!</td></tr>`;
                return;
            }

            const currentUser = getCurrentUser();
            const staff = isManagerOrAdmin();

            reviewsTbody.innerHTML = cachedReviews.map(rv => {
                const isOwner = currentUser && rv.userId === currentUser.id;
                const actions = [];
                if (isOwner) {
                    actions.push(`<button type="button" class="btn btn-secondary btn-sm" data-edit-review="${rv.id}">Edit</button>`);
                }
                if (isOwner || staff) {
                    actions.push(`<button type="button" class="btn btn-danger btn-sm" data-delete-review="${rv.id}">Delete</button>`);
                }
                return `
                    <tr>
                        <td><strong>${escapeHtml(rv.userName)}</strong></td>
                        <td><span class="rating-stars">${renderStars(rv.rating)}</span> (${rv.rating}/5)</td>
                        <td>${escapeHtml(rv.comment)}</td>
                        <td>${formatDateTime(rv.createdAt)}</td>
                        <td>${actions.length ? `<div class="table-actions">${actions.join("")}</div>` : `<span class="helper-text">-</span>`}</td>
                    </tr>
                `;
            }).join("");
        } catch (err) {
            showBanner("reviews-status", "error", err.message);
        }
    }

    restSelect.addEventListener("change", () => {
        resetReviewForm();
        loadReviews();
    });

    if (isLoggedIn()) {
        cancelEditBtn.addEventListener("click", resetReviewForm);

        reviewsTbody.addEventListener("click", async (e) => {
            const editId = e.target.dataset.editReview;
            const deleteId = e.target.dataset.deleteReview;

            if (editId) {
                const rv = cachedReviews.find(item => String(item.id) === editId);
                if (!rv) return;
                editIdInput.value = rv.id;
                ratingSelect.value = String(rv.rating);
                commentInput.value = rv.comment || "";
                submitBtn.textContent = "Update Review";
                cancelEditBtn.classList.remove("hidden");
                commentInput.focus();
                return;
            }

            if (deleteId) {
                if (!window.confirm("Delete review #" + deleteId + "?")) return;
                try {
                    await ApiClient.deleteReview(deleteId);
                    if (editIdInput.value === deleteId) resetReviewForm();
                    showBanner("reviews-status", "success", "Review deleted successfully.");
                    await loadReviews();
                } catch (err) {
                    showBanner("reviews-status", "error", err.message);
                }
            }
        });

        reviewForm.addEventListener("submit", async (e) => {
            e.preventDefault();
            clearBanner("reviews-status");

            const editId = editIdInput.value;
            const restaurantId = Number(restSelect.value);
            const rating = Number(ratingSelect.value);
            const comment = commentInput.value.trim();

            if (!restaurantId || rating < 1 || rating > 5) {
                showBanner("reviews-status", "error", "Please select a restaurant and rating between 1 and 5.");
                return;
            }
            if (!comment) {
                showBanner("reviews-status", "error", "Please enter a written review comment.");
                return;
            }

            try {
                if (editId) {
                    await ApiClient.updateReview(editId, { rating, comment });
                    showBanner("reviews-status", "success", "Your review has been updated.");
                } else {
                    await ApiClient.createReview({ restaurantId, rating, comment });
                    showBanner("reviews-status", "success", "Thank you! Your review has been published.");
                }
                resetReviewForm();
                await loadReviews();
            } catch (err) {
                showBanner("reviews-status", "error", err.message);
            }
        });
    }

    loadRestaurants();
}
