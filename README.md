# 🛍️ Pratik's Digital Product Marketplace

A complete **LOCAL-FIRST** digital product marketplace built with **Java Spring Boot**, **Apache POI (Excel storage)**, and **Razorpay payments**.

Users can browse, purchase, and download digital products (PDFs / Chatbot access) — all data stored in `.xlsx` Excel files.

---

## 🚀 Quick Start

### Prerequisites
- Java 17+
- Maven 3.8+
- A modern browser

### 1. Add Razorpay Keys
Edit `backend/src/main/resources/application.properties`:
```properties
razorpay.key.id=rzp_test_YOUR_KEY_ID
razorpay.key.secret=YOUR_KEY_SECRET
```
> Get keys from: [Razorpay Dashboard → Settings → API Keys](https://dashboard.razorpay.com/app/keys)

### 2. Run the Backend
```bash
cd backend
mvn clean install
mvn spring-boot:run
```
Backend runs at: `http://localhost:8080`

### 3. Open the Frontend
Open `frontend/index.html` in your browser  
*(Or use VS Code Live Server for hot-reload)*

---

## 🧪 Demo Credentials

| Role  | Email            | Password    |
|-------|------------------|-------------|
| User  | user@demo.com    | password123 |
| Admin | admin@demo.com   | admin123    |

---

## 📁 Project Structure

```
Pratiks Products Sell/
├── backend/                    ← Spring Boot API
│   ├── src/main/java/com/marketplace/
│   │   ├── controllers/        ← REST endpoints
│   │   ├── services/           ← Business logic
│   │   ├── models/             ← User, Product, Purchase
│   │   ├── utils/              ← ExcelUtil (Apache POI), JwtUtil
│   │   └── config/             ← Security, DataSeeder
│   └── src/main/resources/
│       ├── application.properties
│       ├── excel/              ← users.xlsx, products.xlsx, purchases.xlsx
│       └── products/           ← Place PDF files here
├── frontend/                   ← HTML/CSS/JS
│   ├── index.html              ← Product listing
│   ├── login.html              ← Login
│   ├── register.html           ← Registration
│   ├── dashboard.html          ← User's purchases
│   ├── product.html            ← Product detail + buy
│   ├── admin.html              ← Admin CRUD panel
│   ├── css/style.css
│   └── js/
│       ├── auth.js             ← JWT auth utilities
│       ├── products.js         ← Product rendering
│       ├── payment.js          ← Razorpay integration
│       └── admin.js            ← Admin operations
└── docs/
    ├── setup.txt               ← Software requirements
    ├── razorpay.txt            ← Payment gateway setup
    ├── run_local.txt           ← Running instructions
    └── deploy_future.txt       ← Production deployment guide
```

---

## ✨ Features

### 👤 User Features
- Register & Login with JWT authentication
- BCrypt password hashing
- Browse all products with discounts
- View product details
- Purchase via Razorpay (UPI, Cards, Net Banking, Wallets)
- Instant PDF download after purchase
- Chatbot access unlock after purchase
- Personal dashboard with purchase history

### ⚙️ Admin Features
- Add new products (PDF or Chatbot type)
- Edit product name, description, price, discount
- Delete products
- Auto-calculated final price from discount %

### 💳 Payment Flow
```
1. User clicks "Buy Now"
2. Backend creates Razorpay order (saves PENDING in Excel)
3. Frontend opens Razorpay Checkout popup
4. User pays (UPI/Card/etc.)
5. Backend verifies HMAC-SHA256 signature
6. Purchase marked COMPLETED in purchases.xlsx
7. Product ID added to user's purchasedProductIds in users.xlsx
8. PDF download link / Chatbot URL shown to user
```

---

## 📊 Excel Data Structure

### users.xlsx
| id | name | email | password | role | purchasedProductIds |
|----|------|-------|----------|------|---------------------|
| uuid | Demo User | user@demo.com | $2a$... (BCrypt) | USER | prod-id-1,prod-id-2 |

### products.xlsx
| id | name | description | price | discount | finalPrice | type | filePath |
|----|------|-------------|-------|----------|------------|------|----------|
| uuid | Java Guide | ... | 999 | 20 | 799 | PDF | java_guide.pdf |

### purchases.xlsx
| id | userId | productId | orderId | paymentId | status | timestamp |
|----|--------|-----------|---------|-----------|--------|-----------|
| uuid | user-id | prod-id | order_xxx | pay_xxx | COMPLETED | 2024-01-15T10:30:00 |

---

## 🔌 API Reference

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| POST | `/api/auth/register` | No | Register new user |
| POST | `/api/auth/login` | No | Login, get JWT token |
| GET | `/api/auth/me` | Yes | Current user info |
| GET | `/api/products` | No | List all products |
| GET | `/api/products/{id}` | No | Get single product |
| GET | `/api/products/my` | Yes | My purchased products |
| GET | `/api/products/download/{id}` | Yes | Download PDF |
| POST | `/api/payment/create-order` | Yes | Create Razorpay order |
| POST | `/api/payment/verify` | Yes | Verify payment |
| GET | `/api/payment/purchases` | Yes | My purchase history |
| GET | `/api/admin/products` | Admin | List products |
| POST | `/api/admin/products` | Admin | Add product |
| PUT | `/api/admin/products/{id}` | Admin | Update product |
| DELETE | `/api/admin/products/{id}` | Admin | Delete product |

---

## 🧰 Tech Stack

| Layer | Technology |
|-------|-----------|
| Backend | Java 17, Spring Boot 3.2 |
| Security | Spring Security, BCrypt, JWT (JJWT 0.11.5) |
| Storage | Apache POI 5.2.5 (.xlsx Excel files) |
| Payments | Razorpay Java SDK 1.4.3 |
| Frontend | HTML5, CSS3, Vanilla JavaScript |
| Build | Apache Maven |

---

## 📂 Adding Your Own PDF Products

1. Place your PDF file in `backend/src/main/resources/products/`
   ```
   backend/src/main/resources/products/
   └── your-ebook.pdf
   ```

2. Login as admin → Admin Panel → Add Product
   - Type: **PDF**
   - File Path: `your-ebook.pdf` (filename only)

3. Users who purchase will get a download link automatically!

---

## 🔒 Security Notes

- Passwords hashed with BCrypt (cost factor 10)
- JWT tokens expire in 24 hours
- PDF downloads are gated — only accessible to buyers
- Payment signatures verified with HMAC-SHA256
- Synchronized Excel access prevents file corruption

---

## 📖 Documentation

| File | Contents |
|------|----------|
| `docs/setup.txt` | Required software, folder explanation |
| `docs/razorpay.txt` | Razorpay account setup, test keys |
| `docs/run_local.txt` | Complete local run instructions |
| `docs/deploy_future.txt` | Production deployment (domain, hosting, HTTPS, live payments) |

---

## 🔮 Future Improvements

- [ ] Migrate Excel → PostgreSQL/MySQL for production
- [ ] Email notifications after purchase
- [ ] Coupon/promo code system
- [ ] Admin sales analytics dashboard
- [ ] Product rating & reviews
- [ ] Multiple product images
- [ ] Invoice PDF generation
- [ ] Webhook for Razorpay failed payments

---

## 👨‍💻 Built By

**Pratik Raj** — Digital Product Marketplace  
Powered by Java Spring Boot + Apache POI + Razorpay

---

*For setup help, see `docs/run_local.txt`. For deployment, see `docs/deploy_future.txt`.*

