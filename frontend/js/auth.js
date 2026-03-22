// ============================================
// auth.js - Authentication utilities
// Handles JWT storage, login, register, logout
// ============================================

/**
 * API_BASE — automatically switches between local dev and production.
 *
 * • Local dev  (localhost / 127.0.0.1)  → http://localhost:9090/api
 * • Production (any other domain)       → /api  (same-origin, works behind Nginx/Railway)
 *
 * If your production backend is on a DIFFERENT domain than the frontend,
 * replace the production value with your full backend URL, e.g.:
 *   'https://api.yourdomain.com/api'
 */
const isLocalDev = window.location.hostname === 'localhost' ||
                   window.location.hostname === '127.0.0.1';
const API_BASE = isLocalDev ? 'http://localhost:9090/api' : '/api';

// ─── TOKEN MANAGEMENT ───
const Auth = {
    /**
     * Saves auth data to localStorage after login.
     */
    save(data) {
        localStorage.setItem('token', data.token);
        localStorage.setItem('userId', data.userId);
        localStorage.setItem('userName', data.name);
        localStorage.setItem('userEmail', data.email);
        localStorage.setItem('userRole', data.role);
    },

    /**
     * Returns the stored JWT token.
     */
    getToken() {
        return localStorage.getItem('token');
    },

    /**
     * Returns the stored user ID.
     */
    getUserId() {
        return localStorage.getItem('userId');
    },

    /**
     * Returns the stored username.
     */
    getUserName() {
        return localStorage.getItem('userName');
    },

    /**
     * Returns the stored user role.
     */
    getRole() {
        return localStorage.getItem('userRole');
    },

    /**
     * Returns true if the user is logged in (has a token).
     */
    isLoggedIn() {
        return !!localStorage.getItem('token');
    },

    /**
     * Returns true if the user has ADMIN role.
     */
    isAdmin() {
        return localStorage.getItem('userRole') === 'ADMIN';
    },

    /**
     * Returns Authorization header object for API calls.
     */
    headers() {
        return {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${Auth.getToken()}`
        };
    },

    /**
     * Clears all auth data and redirects to login.
     */
    logout() {
        localStorage.removeItem('token');
        localStorage.removeItem('userId');
        localStorage.removeItem('userName');
        localStorage.removeItem('userEmail');
        localStorage.removeItem('userRole');
        window.location.href = 'login.html';
    },

    /**
     * Redirects to login if not authenticated.
     */
    requireAuth() {
        if (!Auth.isLoggedIn()) {
            window.location.href = 'login.html';
            return false;
        }
        return true;
    },

    /**
     * Redirects to dashboard if already logged in (for login/register pages).
     */
    redirectIfLoggedIn() {
        if (Auth.isLoggedIn()) {
            window.location.href = 'dashboard.html';
        }
    }
};

// ─── API HELPERS ───

/**
 * Makes an API call and returns JSON response.
 */
async function apiCall(endpoint, method = 'GET', body = null, requireAuth = false) {
    const options = {
        method,
        headers: requireAuth ? Auth.headers() : { 'Content-Type': 'application/json' }
    };
    if (body) {
        options.body = JSON.stringify(body);
    }
    const response = await fetch(API_BASE + endpoint, options);
    return response.json();
}

// ─── TOAST NOTIFICATIONS ───

/**
 * Shows a toast notification at the bottom-right of the screen.
 */
function showToast(message, type = 'success', duration = 4000) {
    let container = document.getElementById('toast-container');
    if (!container) {
        container = document.createElement('div');
        container.id = 'toast-container';
        container.className = 'toast-container';
        document.body.appendChild(container);
    }

    const toast = document.createElement('div');
    toast.className = `toast ${type}`;
    toast.innerHTML = `
        <span>${type === 'success' ? '✅' : type === 'error' ? '❌' : 'ℹ️'}</span>
        <span>${message}</span>
    `;
    container.appendChild(toast);

    setTimeout(() => {
        toast.style.animation = 'slideIn 0.3s ease reverse';
        setTimeout(() => toast.remove(), 300);
    }, duration);
}

// ─── NAVBAR UPDATE ───

/**
 * Updates the navbar to show user info or login/register links.
 */
function updateNavbar() {
    const navAuth = document.getElementById('nav-auth');
    const navUser = document.getElementById('nav-user');

    if (!navAuth || !navUser) return;

    if (Auth.isLoggedIn()) {
        navAuth.classList.add('hidden');
        navUser.classList.remove('hidden');

        const nameEl = document.getElementById('nav-user-name');
        if (nameEl) nameEl.textContent = Auth.getUserName();

        // Show admin link if admin
        const adminLink = document.getElementById('nav-admin-link');
        if (adminLink && Auth.isAdmin()) {
            adminLink.classList.remove('hidden');
        }
    } else {
        navAuth.classList.remove('hidden');
        navUser.classList.add('hidden');
    }
}

// ─── REGISTER FORM ───

async function handleRegister(event) {
    event.preventDefault();
    const form = event.target;
    const btn = form.querySelector('[type="submit"]');
    const alertEl = document.getElementById('alert');

    const name     = form.name.value.trim();
    const email    = form.email.value.trim();
    const password = form.password.value;

    if (!name || !email || !password) {
        showAlert(alertEl, 'Please fill in all fields', 'danger');
        return;
    }

    btn.disabled = true;
    btn.textContent = 'Creating account...';

    try {
        const data = await apiCall('/auth/register', 'POST', { name, email, password });

        if (data.success) {
            showAlert(alertEl, '🎉 ' + data.message, 'success');
            setTimeout(() => window.location.href = 'login.html', 1500);
        } else {
            showAlert(alertEl, data.message, 'danger');
        }
    } catch (err) {
        showAlert(alertEl, 'Connection error. Make sure the backend is running on port 9090.', 'danger');
    } finally {
        btn.disabled = false;
        btn.textContent = 'Create Account';
    }
}

// ─── LOGIN FORM ───

async function handleLogin(event) {
    event.preventDefault();
    const form = event.target;
    const btn = form.querySelector('[type="submit"]');
    const alertEl = document.getElementById('alert');

    const email    = form.email.value.trim();
    const password = form.password.value;

    if (!email || !password) {
        showAlert(alertEl, 'Please enter email and password', 'danger');
        return;
    }

    btn.disabled = true;
    btn.textContent = 'Signing in...';

    try {
        const data = await apiCall('/auth/login', 'POST', { email, password });

        if (data.success) {
            Auth.save(data);
            showToast('Welcome back, ' + data.name + '! 👋');
            setTimeout(() => window.location.href = 'dashboard.html', 800);
        } else {
            showAlert(alertEl, data.message, 'danger');
        }
    } catch (err) {
        showAlert(alertEl, 'Connection error. Make sure the backend is running on port 9090.', 'danger');
    } finally {
        btn.disabled = false;
        btn.textContent = 'Sign In';
    }
}

// ─── ALERT HELPER ───

function showAlert(el, message, type) {
    if (!el) return;
    el.className = `alert alert-${type}`;
    el.textContent = message;
    el.style.display = 'flex';
}

function hideAlert(el) {
    if (el) el.style.display = 'none';
}

// ─── PRICE FORMATTER ───

function formatPrice(amount) {
    return '₹' + Number(amount).toLocaleString('en-IN', {
        minimumFractionDigits: 0,
        maximumFractionDigits: 0
    });
}

