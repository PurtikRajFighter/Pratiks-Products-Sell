// ============================================
// products.js - Product listing and rendering
// ============================================

/**
 * Fetches all products from the API.
 */
async function fetchProducts() {
    try {
        const data = await apiCall('/products');
        if (data.success) return data.products;
        throw new Error(data.message);
    } catch (err) {
        console.error('Failed to fetch products:', err);
        return [];
    }
}

/**
 * Fetches a single product by ID.
 */
async function fetchProduct(productId) {
    try {
        const data = await apiCall('/products/' + productId);
        if (data.success) return data.product;
        return null;
    } catch (err) {
        console.error('Failed to fetch product:', err);
        return null;
    }
}

/**
 * Returns the list of purchased product IDs for the logged-in user.
 * Reads from user info API or localStorage.
 */
async function getPurchasedProductIds() {
    if (!Auth.isLoggedIn()) return [];
    try {
        const data = await fetch(API_BASE + '/auth/me', {
            headers: Auth.headers()
        }).then(r => r.json());

        if (data.success && data.purchasedProductIds) {
            return data.purchasedProductIds.split(',').filter(id => id.trim() !== '');
        }
        return [];
    } catch (err) {
        console.error('Failed to fetch user info:', err);
        return [];
    }
}

/**
 * Renders the product type icon and badge.
 */
function getProductIconAndBadge(type) {
    if (type === 'PDF') {
        return {
            icon: '📄',
            iconClass: 'pdf',
            badgeClass: 'badge-pdf',
            badgeText: 'PDF'
        };
    } else {
        return {
            icon: '🤖',
            iconClass: 'chatbot',
            badgeClass: 'badge-chatbot',
            badgeText: 'Chatbot'
        };
    }
}

/**
 * Renders a single product card HTML.
 */
function renderProductCard(product, isPurchased = false) {
    const { icon, iconClass, badgeClass, badgeText } = getProductIconAndBadge(product.type);
    const hasDiscount = product.discount > 0;

    const pricingHTML = hasDiscount
        ? `<div class="product-pricing">
               <span class="price-final">${formatPrice(product.finalPrice)}</span>
               <span class="price-original">${formatPrice(product.price)}</span>
               <span class="discount-badge">${product.discount}% OFF</span>
           </div>`
        : `<div class="product-pricing">
               <span class="price-final">${formatPrice(product.finalPrice)}</span>
           </div>`;

    const footerHTML = isPurchased
        ? `<span class="purchased-badge">✅ Purchased —
               ${product.type === 'PDF'
                   ? `<a href="#" onclick="downloadProduct('${product.id}', '${Auth.getUserId()}')" style="color:inherit;">Download PDF</a>`
                   : 'Access Chatbot'}
           </span>`
        : `<button class="btn btn-primary w-100" onclick="openProductDetail('${product.id}')">
               View Details
           </button>
           <button class="btn btn-outline" onclick="buyNow('${product.id}')">
               Buy Now
           </button>`;

    return `
        <div class="product-card" id="product-${product.id}">
            <div class="product-card-header">
                <div class="product-icon ${iconClass}">${icon}</div>
                <div>
                    <span class="product-type-badge ${badgeClass}">${badgeText}</span>
                    <div class="mt-1 text-muted" style="font-size:0.8rem;">Digital Product</div>
                </div>
            </div>
            <div class="product-card-body">
                <div class="product-name">${product.name}</div>
                <div class="product-description">${product.description}</div>
                ${pricingHTML}
            </div>
            <div class="product-card-footer">
                ${footerHTML}
            </div>
        </div>
    `;
}

/**
 * Loads and renders all products into the grid.
 */
async function loadProducts(containerId = 'products-grid') {
    const container = document.getElementById(containerId);
    if (!container) return;

    // Show loading spinner
    container.innerHTML = `
        <div class="loading-container" style="grid-column:1/-1">
            <div class="spinner"></div>
            <p>Loading products...</p>
        </div>
    `;

    const [products, purchasedIds] = await Promise.all([
        fetchProducts(),
        getPurchasedProductIds()
    ]);

    if (!products || products.length === 0) {
        container.innerHTML = `
            <div class="empty-state" style="grid-column:1/-1">
                <div class="empty-state-icon">📦</div>
                <h3>No Products Available</h3>
                <p>Check back soon for new digital products!</p>
            </div>
        `;
        return;
    }

    container.innerHTML = products.map(product => {
        const isPurchased = purchasedIds.includes(product.id);
        return renderProductCard(product, isPurchased);
    }).join('');
}

/**
 * Navigates to the product detail page.
 */
function openProductDetail(productId) {
    window.location.href = `product.html?id=${productId}`;
}

/**
 * Initiates the buy flow — checks login then creates order.
 */
async function buyNow(productId) {
    if (!Auth.isLoggedIn()) {
        showToast('Please login to purchase products', 'error');
        setTimeout(() => window.location.href = 'login.html', 1200);
        return;
    }
    // Redirect to product detail page to use the checkout
    window.location.href = `product.html?id=${productId}&buy=1`;
}

/**
 * Triggers an authenticated PDF download from the product listing card.
 */
async function downloadProduct(productId, userId) {
    if (!Auth.isLoggedIn()) { showToast('Please login first', 'error'); return; }
    const url     = `/api/products/download/${productId}?userId=${userId}`;
    const baseUrl = isLocalDev ? 'http://localhost:9090' : '';
    try {
        const response = await fetch(baseUrl + url, {
            headers: { 'Authorization': 'Bearer ' + Auth.getToken() }
        });
        if (response.status === 401) { showToast('Session expired — please login again', 'error'); return; }
        if (!response.ok) { showToast('Download failed — try from your dashboard', 'error'); return; }
        const blob    = await response.blob();
        const blobUrl = URL.createObjectURL(blob);
        const a       = document.createElement('a');
        a.href        = blobUrl;
        a.download    = productId + '.pdf';
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        URL.revokeObjectURL(blobUrl);
        showToast('Download started! ✅', 'success');
    } catch (err) {
        showToast('Network error — try from your dashboard', 'error');
    }
}

