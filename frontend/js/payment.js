// ============================================
// payment.js - Razorpay payment integration
// ============================================

/**
 * Initiates the full Razorpay payment flow for a product.
 *
 * Flow:
 * 1. Call backend to create Razorpay order
 * 2. Open Razorpay Checkout popup
 * 3. On payment success → call backend to verify signature
 * 4. On verification success → show access details
 *
 * @param {string} productId - The product to purchase
 */
async function initiatePayment(productId) {
    if (!Auth.isLoggedIn()) {
        showToast('Please login to purchase', 'error');
        setTimeout(() => window.location.href = 'login.html', 1200);
        return;
    }

    const btn = document.getElementById('buy-btn');
    if (btn) {
        btn.disabled = true;
        btn.innerHTML = '<span class="spinner" style="width:20px;height:20px;border-width:2px;margin:0"></span> &nbsp;Processing...';
    }

    try {
        // Step 1: Create order on backend
        const couponCode = window._pendingCoupon || null;
        const orderData = await fetch(API_BASE + '/payment/create-order', {
            method: 'POST',
            headers: Auth.headers(),
            body: JSON.stringify({ productId, couponCode })
        }).then(r => r.json());

        if (!orderData.success) {
            showToast(orderData.message || 'Failed to create order', 'error');
            resetBuyButton(btn);
            return;
        }

        // Show coupon savings if applied
        if (orderData.couponApplied) {
            showToast('Coupon ' + orderData.couponApplied + ' applied! You save ' + formatPrice(orderData.couponSavings), 'success');
        }

        // Step 2: Open Razorpay Checkout popup
        const options = {
            key: orderData.keyId,                  // Razorpay Test Key ID
            amount: orderData.amount,               // Amount in paise
            currency: orderData.currency,           // INR
            name: 'Digital Marketplace',
            description: orderData.productName,
            order_id: orderData.orderId,            // Razorpay order ID

            // Called when payment is successful
            handler: async function(response) {
                await verifyPayment(
                    response.razorpay_order_id,
                    response.razorpay_payment_id,
                    response.razorpay_signature,
                    productId
                );
            },

            // Pre-fill user info
            prefill: {
                name:  orderData.userName,
                email: orderData.userEmail
            },

            // Appearance
            theme: {
                color: '#6c47ff'
            },

            // Called when user closes the payment popup without paying
            modal: {
                ondismiss: function() {
                    showToast('Payment cancelled', 'error');
                    resetBuyButton(btn);
                }
            }
        };

        // Load Razorpay script if not already loaded
        await loadRazorpayScript();

        const rzp = new Razorpay(options);

        rzp.on('payment.failed', function(response) {
            console.error('Payment failed:', response.error);
            showToast('Payment failed: ' + response.error.description, 'error');
            window._pendingCoupon = null;
            resetBuyButton(btn);
        });

        rzp.open();

    } catch (err) {
        console.error('Payment initiation error:', err);
        showToast('Payment error. Please try again.', 'error');
        resetBuyButton(btn);
    }
}

/**
 * Verifies the Razorpay payment with the backend.
 * On success, shows the download link or chatbot access.
 */
async function verifyPayment(orderId, paymentId, signature, productId) {
    try {
        showToast('Verifying payment...', 'success');

        const verifyData = await fetch(API_BASE + '/payment/verify', {
            method: 'POST',
            headers: Auth.headers(),
            body: JSON.stringify({
                razorpay_order_id:   orderId,
                razorpay_payment_id: paymentId,
                razorpay_signature:  signature
            })
        }).then(r => r.json());

        if (verifyData.success) {
            // Payment verified!
            showToast('🎉 Payment successful! Product unlocked.', 'success');

            // Show access section
            const accessSection = document.getElementById('access-section');
            const buySection    = document.getElementById('buy-section');

            if (buySection)    buySection.classList.add('hidden');
            if (accessSection) {
                accessSection.classList.remove('hidden');

                // PDF Download
                if (verifyData.productType === 'PDF' && verifyData.downloadUrl) {
                    const dlLink = document.getElementById('download-link');
                    if (dlLink) {
                        dlLink.href = API_BASE + verifyData.downloadUrl.replace('/api', '') + '&Authorization=' + Auth.getToken();
                        // Use fetch-based download so we can send auth header
                        dlLink.onclick = (e) => {
                            e.preventDefault();
                            downloadWithAuth(verifyData.downloadUrl, verifyData.productName, Auth.getToken());
                        };
                    }
                }

                // Chatbot Access
                if (verifyData.productType === 'CHATBOT' && verifyData.chatbotUrl) {
                    const chatbotLink = document.getElementById('chatbot-link');
                    if (chatbotLink) {
                        chatbotLink.href    = verifyData.chatbotUrl;
                        chatbotLink.target  = '_blank';
                    }
                }
            }

            // Scroll to access section
            if (accessSection) {
                accessSection.scrollIntoView({ behavior: 'smooth', block: 'center' });
            }

        } else {
            showToast(verifyData.message || 'Payment verification failed', 'error');
        }

    } catch (err) {
        console.error('Verification error:', err);
        showToast('Verification failed. Contact support with payment ID: ' + paymentId, 'error');
    }
}

/**
 * Downloads a file with Authorization header (for protected PDF downloads).
 */
async function downloadWithAuth(url, filename, token) {
    const baseUrl = isLocalDev ? 'http://localhost:9090' : '';
    try {
        const response = await fetch(baseUrl + url, {
            headers: { 'Authorization': 'Bearer ' + token }
        });

        if (response.status === 401) { showToast('Session expired — please login again', 'error'); return; }
        if (!response.ok) { showToast('Download failed. Find it in your dashboard.', 'error'); return; }

        const blob    = await response.blob();
        const blobUrl = URL.createObjectURL(blob);
        const a       = document.createElement('a');
        a.href        = blobUrl;
        a.download    = filename.replace(/[^a-zA-Z0-9 ]/g, '_') + '.pdf';
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        URL.revokeObjectURL(blobUrl);
        showToast('Download started! ✅', 'success');
    } catch (err) {
        showToast('Network error — check your dashboard to download.', 'error');
        console.error('Download error:', err);
    }
}

/**
 * Dynamically loads the Razorpay Checkout.js script.
 */
function loadRazorpayScript() {
    return new Promise((resolve, reject) => {
        if (window.Razorpay) {
            resolve();
            return;
        }
        const script = document.createElement('script');
        script.src = 'https://checkout.razorpay.com/v1/checkout.js';
        script.onload = resolve;
        script.onerror = () => reject(new Error('Failed to load Razorpay script'));
        document.head.appendChild(script);
    });
}

/**
 * Resets the Buy button to its original state.
 */
function resetBuyButton(btn) {
    if (btn) {
        btn.disabled = false;
        btn.innerHTML = '🛒 Buy Now — Pay Securely';
    }
}

