// ============================================
// admin.js - Admin panel product management
// ============================================

let editingProductId = null;

/**
 * Loads all products into the admin table.
 */
async function loadAdminProducts() {
    const tbody = document.getElementById('products-tbody');
    if (!tbody) return;

    tbody.innerHTML = `<tr><td colspan="7" class="text-center text-muted">Loading...</td></tr>`;

    try {
        const data = await fetch(API_BASE + '/admin/products', {
            headers: Auth.headers()
        }).then(r => r.json());

        if (!data.success) {
            tbody.innerHTML = `<tr><td colspan="7" class="text-center text-danger">Error: ${data.message}</td></tr>`;
            return;
        }

        const products = data.products;

        if (!products || products.length === 0) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="7" class="text-center" style="padding:3rem">
                        <div class="empty-state-icon">📦</div>
                        <div>No products yet. Add your first product!</div>
                    </td>
                </tr>
            `;
            return;
        }

        tbody.innerHTML = products.map(p => `
            <tr>
                <td style="max-width:200px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap">
                    <strong>${p.name}</strong>
                </td>
                <td>
                    <span class="product-type-badge ${p.type === 'PDF' ? 'badge-pdf' : 'badge-chatbot'}">
                        ${p.type}
                    </span>
                </td>
                <td>${formatPrice(p.price)}</td>
                <td>${p.discount}%</td>
                <td><strong>${formatPrice(p.finalPrice)}</strong></td>
                <td style="max-width:150px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;color:var(--text-muted)">
                    ${p.filePath || '—'}
                </td>
                <td>
                    <button class="btn btn-sm btn-outline" onclick="openEditModal('${p.id}')">✏️ Edit</button>
                    <button class="btn btn-sm btn-danger" onclick="deleteProduct('${p.id}', '${p.name.replace(/'/g, "\\'")}')">🗑️</button>
                </td>
            </tr>
        `).join('');

    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="7" class="text-center text-danger">Connection error</td></tr>`;
        console.error('Admin load error:', err);
    }

    // Update stats
    updateAdminStats();
}

/**
 * Updates the admin stats counters.
 */
async function updateAdminStats() {
    try {
        const [productsData] = await Promise.all([
            fetch(API_BASE + '/admin/products', { headers: Auth.headers() }).then(r => r.json())
        ]);
        const countEl = document.getElementById('stat-products');
        if (countEl && productsData.success) {
            countEl.textContent = productsData.products.length;
        }
    } catch (e) { /* ignore */ }
}

/**
 * Opens the Add Product modal.
 */
function openAddModal() {
    editingProductId = null;
    document.getElementById('modal-title').textContent = '➕ Add New Product';
    document.getElementById('product-form').reset();
    document.getElementById('product-modal').classList.add('show');
}

/**
 * Opens the Edit Product modal prefilled with product data.
 */
async function openEditModal(productId) {
    try {
        const data = await apiCall('/products/' + productId);
        if (!data.success) return;

        const p = data.product;
        editingProductId = p.id;

        document.getElementById('modal-title').textContent = '✏️ Edit Product';
        document.getElementById('p-name').value        = p.name;
        document.getElementById('p-description').value = p.description;
        document.getElementById('p-price').value       = p.price;
        document.getElementById('p-discount').value    = p.discount;
        document.getElementById('p-type').value        = p.type;
        document.getElementById('p-filepath').value    = p.filePath;

        document.getElementById('product-modal').classList.add('show');
    } catch (err) {
        showToast('Failed to load product', 'error');
    }
}

/**
 * Closes the product modal.
 */
function closeModal() {
    document.getElementById('product-modal').classList.remove('show');
    editingProductId = null;
}

/**
 * Handles form submission for add/edit product.
 */
async function handleProductForm(event) {
    event.preventDefault();
    const form = event.target;
    const btn  = form.querySelector('[type="submit"]');

    const payload = {
        name:        document.getElementById('p-name').value.trim(),
        description: document.getElementById('p-description').value.trim(),
        price:       parseFloat(document.getElementById('p-price').value),
        discount:    parseFloat(document.getElementById('p-discount').value) || 0,
        type:        document.getElementById('p-type').value,
        filePath:    document.getElementById('p-filepath').value.trim()
    };

    if (!payload.name || !payload.price || !payload.type) {
        showToast('Name, price, and type are required', 'error');
        return;
    }

    btn.disabled = true;
    btn.textContent = 'Saving...';

    try {
        let response;
        if (editingProductId) {
            // Update existing product
            response = await fetch(API_BASE + '/admin/products/' + editingProductId, {
                method:  'PUT',
                headers: Auth.headers(),
                body:    JSON.stringify(payload)
            }).then(r => r.json());
        } else {
            // Add new product
            response = await fetch(API_BASE + '/admin/products', {
                method:  'POST',
                headers: Auth.headers(),
                body:    JSON.stringify(payload)
            }).then(r => r.json());
        }

        if (response.success) {
            showToast(editingProductId ? 'Product updated!' : 'Product added!', 'success');
            closeModal();
            loadAdminProducts();
        } else {
            showToast(response.message || 'Failed to save product', 'error');
        }

    } catch (err) {
        showToast('Connection error', 'error');
        console.error(err);
    } finally {
        btn.disabled = false;
        btn.textContent = 'Save Product';
    }
}

/**
 * Deletes a product after confirmation.
 */
async function deleteProduct(productId, productName) {
    if (!confirm(`Delete product "${productName}"?\nThis cannot be undone.`)) return;

    try {
        const data = await fetch(API_BASE + '/admin/products/' + productId, {
            method:  'DELETE',
            headers: Auth.headers()
        }).then(r => r.json());

        if (data.success) {
            showToast('Product deleted', 'success');
            loadAdminProducts();
        } else {
            showToast(data.message || 'Failed to delete', 'error');
        }
    } catch (err) {
        showToast('Connection error', 'error');
    }
}

// Close modal when clicking outside
document.addEventListener('click', function(e) {
    const modal = document.getElementById('product-modal');
    if (modal && e.target === modal) {
        closeModal();
    }
});

