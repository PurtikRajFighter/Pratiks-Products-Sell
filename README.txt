=============================================
PRATIK'S DIGITAL PRODUCT MARKETPLACE
=============================================
A complete digital product marketplace built with Java Spring Boot,
Apache POI (Excel storage), and Razorpay payments.

Users can browse, purchase, and download digital products (PDFs or
Chatbot access). All data is stored in .xlsx Excel files.


=============================================
QUICK START
=============================================

1. PREREQUISITES
   - Java 17+  (https://adoptium.net/)
   - Maven 3.8+  (brew install maven  or  https://maven.apache.org)
   - A modern browser (Chrome / Firefox / Edge)

2. ADD RAZORPAY KEYS
   Edit: backend/src/main/resources/application.properties
     razorpay.key.id=rzp_test_YOUR_KEY_ID
     razorpay.key.secret=YOUR_KEY_SECRET
   Get keys from: https://dashboard.razorpay.com/app/keys

3. RUN THE BACKEND
   cd backend
   mvn clean install
   mvn spring-boot:run
   Backend runs at: http://localhost:9090

4. OPEN THE FRONTEND
   Open frontend/index.html in your browser
   (or use VS Code Live Server for hot-reload on port 5500)


=============================================
LOGIN CREDENTIALS
=============================================

--- DEMO USER (for testing purchases & downloads) ---
  Email:    user@demo.com
  Password: password123

--- ADMIN (for managing products, prices, uploads) ---
  Email:    admin@demo.com
  Password: admin123
  Panel:    http://localhost:5500/admin.html

  !! CHANGE THE ADMIN PASSWORD BEFORE GOING LIVE !!
  See docs/managing_products.txt for how to change it.


=============================================
PROJECT STRUCTURE
=============================================

Pratiks Products Sell/
├── backend/
│   ├── src/main/java/com/marketplace/
│   │   ├── controllers/     <- REST endpoints (Auth, Product, Payment, Admin)
│   │   ├── services/        <- Business logic
│   │   ├── models/          <- User, Product, Purchase
│   │   ├── utils/           <- ExcelUtil (Apache POI), JwtUtil
│   │   └── config/          <- SecurityConfig, DataSeeder, GlobalExceptionHandler
│   └── src/main/resources/
│       ├── application.properties
│       ├── excel/           <- users.xlsx, products.xlsx, purchases.xlsx
│       └── products/        <- Place your PDF files here
├── frontend/
│   ├── index.html           <- Product listing (homepage)
│   ├── login.html           <- Login page
│   ├── register.html        <- Registration page
│   ├── dashboard.html       <- User's purchased products
│   ├── product.html         <- Product detail + Buy button
│   ├── admin.html           <- Admin panel (add/edit/delete products)
│   ├── css/style.css
│   └── js/
│       ├── auth.js          <- JWT auth, API base URL, login/register forms
│       ├── products.js      <- Product listing and detail rendering
│       ├── payment.js       <- Razorpay integration
│       └── admin.js         <- Admin CRUD operations
└── docs/
    ├── setup.txt            <- Software requirements
    ├── razorpay.txt         <- Payment gateway setup
    ├── run_local.txt        <- Complete local run instructions
    ├── deploy_future.txt    <- Production deployment guide
    ├── managing_products.txt  <- How to add/edit products, upload PDFs
    └── production_readiness.txt  <- Security & production checklist


=============================================
FEATURES
=============================================

USER FEATURES
  - Register & Login with JWT authentication
  - BCrypt password hashing
  - Browse all products with discount pricing
  - Purchase via Razorpay (UPI, Cards, Net Banking, Wallets)
  - Instant PDF download after purchase
  - Chatbot access unlock after purchase
  - Personal dashboard with purchase history

ADMIN FEATURES
  - Add new products (PDF or Chatbot type)
  - Edit name, description, price, discount
  - Delete products
  - Auto-calculated final price from discount %

PAYMENT FLOW
  1. User clicks "Buy Now"
  2. Backend creates Razorpay order (saves PENDING in Excel)
  3. Frontend opens Razorpay Checkout popup
  4. User pays (UPI / Card / etc.)
  5. Backend verifies HMAC-SHA256 signature
  6. Purchase marked COMPLETED in purchases.xlsx
  7. Product ID added to user's purchasedProductIds
  8. PDF download link / Chatbot URL shown to user
  * Razorpay webhook at /api/payment/webhook acts as backup


=============================================
API REFERENCE
=============================================

  POST   /api/auth/register              Register new user
  POST   /api/auth/login                 Login, receive JWT token
  GET    /api/auth/me                    Current user info (auth required)
  GET    /api/products                   List all products (public)
  GET    /api/products/{id}              Get single product (public)
  GET    /api/products/my               My purchased products (auth)
  GET    /api/products/download/{id}    Download PDF (auth + purchased)
  POST   /api/payment/create-order      Create Razorpay order (auth)
  POST   /api/payment/verify            Verify payment (auth)
  GET    /api/payment/purchases         Purchase history (auth)
  POST   /api/payment/webhook           Razorpay server webhook (no auth)
  GET    /api/admin/products            List products (admin)
  POST   /api/admin/products            Add product (admin)
  PUT    /api/admin/products/{id}       Update product (admin)
  DELETE /api/admin/products/{id}       Delete product (admin)
  GET    /actuator/health               Health check (public)


=============================================
TECH STACK
=============================================

  Backend:    Java 17, Spring Boot 3.2
  Security:   Spring Security, BCrypt, JWT (JJWT 0.11.5)
  Storage:    Apache POI 5.2.5 (.xlsx Excel files)
  Payments:   Razorpay Java SDK 1.4.3
  Rate Limit: Bucket4j 7.6.0 (5 login attempts/min per IP)
  Frontend:   HTML5, CSS3, Vanilla JavaScript
  Build:      Apache Maven


=============================================
ADDING PDF PRODUCTS
=============================================

1. Place your PDF in: backend/src/main/resources/products/
   Example: backend/src/main/resources/products/your-ebook.pdf

2. Login as admin -> Admin Panel -> Add Product
   - Type: PDF
   - File Path: your-ebook.pdf  (filename only, no path)

3. Users who purchase will get a download link automatically.

In production, set PRODUCTS_PATH env var to a folder outside the JAR:
  PRODUCTS_PATH=/var/data/products


=============================================
SECURITY NOTES
=============================================

  - Passwords hashed with BCrypt (cost factor 10)
  - JWT tokens expire in 24 hours
  - PDF downloads gated — only accessible to verified buyers
  - Payment signatures verified with HMAC-SHA256
  - Login rate-limited: 5 attempts per minute per IP
  - Webhook signature verified before processing
  - CORS restricted to configured origins only

Before going live set these env variables on your server:
  JWT_SECRET=<64+ random characters>
  RAZORPAY_KEY_ID=rzp_live_...
  RAZORPAY_KEY_SECRET=...
  CORS_ALLOWED_ORIGINS=https://yourdomain.com
  PRODUCTS_PATH=/var/data/products


=============================================
DOCUMENTATION
=============================================

  docs/setup.txt                Required software, folder explanation
  docs/razorpay.txt             Razorpay account + test key setup
  docs/run_local.txt            Complete local run instructions
  docs/deploy_future.txt        Production deployment guide
  docs/managing_products.txt    How to add/edit products, upload PDFs
  docs/production_readiness.txt Security & production checklist


=============================================
BUILT BY
=============================================

Pratik Raj — Digital Product Marketplace
Powered by Java Spring Boot + Apache POI + Razorpay

