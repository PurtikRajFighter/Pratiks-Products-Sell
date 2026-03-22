package com.marketplace.utils;

import com.marketplace.models.Product;
import com.marketplace.models.Purchase;
import com.marketplace.models.User;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.io.*;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

/**
 * ExcelUtil - Thread-safe utility class for reading/writing Excel files.
 * Uses Apache POI to handle .xlsx files.
 * All public methods are synchronized to prevent concurrent write corruption.
 */
@Component
public class ExcelUtil {

    private static final Logger logger = Logger.getLogger(ExcelUtil.class.getName());

    @Value("${excel.base-path}")
    private String basePath;

    private String usersFile;
    private String productsFile;
    private String purchasesFile;

    // Column headers for each sheet
    private static final String[] USER_HEADERS     = {"id", "name", "email", "password", "role", "purchasedProductIds"};
    private static final String[] PRODUCT_HEADERS  = {"id", "name", "description", "price", "discount", "finalPrice", "type", "filePath"};
    private static final String[] PURCHASE_HEADERS = {"id", "userId", "productId", "orderId", "paymentId", "status", "timestamp"};

    @PostConstruct
    public void init() {
        usersFile     = basePath + "/users.xlsx";
        productsFile  = basePath + "/products.xlsx";
        purchasesFile = basePath + "/purchases.xlsx";

        // Create Excel files with headers if they do not exist
        ensureFileExists(usersFile, USER_HEADERS);
        ensureFileExists(productsFile, PRODUCT_HEADERS);
        ensureFileExists(purchasesFile, PURCHASE_HEADERS);
    }

    // ─────────────────────────────────────────
    // FILE INITIALIZATION
    // ─────────────────────────────────────────

    /**
     * Creates an Excel file with the given headers if it does not already exist.
     */
    private synchronized void ensureFileExists(String filePath, String[] headers) {
        File file = new File(filePath);
        if (!file.exists()) {
            try {
                file.getParentFile().mkdirs();
                Workbook workbook = new XSSFWorkbook();
                Sheet sheet = workbook.createSheet("Sheet1");
                Row headerRow = sheet.createRow(0);
                for (int i = 0; i < headers.length; i++) {
                    headerRow.createCell(i).setCellValue(headers[i]);
                }
                try (FileOutputStream fos = new FileOutputStream(file)) {
                    workbook.write(fos);
                }
                workbook.close();
                logger.info("Created Excel file: " + filePath);
            } catch (IOException e) {
                logger.severe("Failed to create Excel file: " + filePath + " - " + e.getMessage());
            }
        }
    }

    // ─────────────────────────────────────────
    // USER OPERATIONS
    // ─────────────────────────────────────────

    /**
     * Reads all users from users.xlsx
     */
    public synchronized List<User> readAllUsers() {
        List<User> users = new ArrayList<>();
        try (Workbook workbook = openWorkbook(usersFile)) {
            if (workbook == null) return users;
            Sheet sheet = workbook.getSheetAt(0);
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                User user = new User();
                user.setId(getCellString(row, 0));
                user.setName(getCellString(row, 1));
                user.setEmail(getCellString(row, 2));
                user.setPassword(getCellString(row, 3));
                user.setRole(getCellString(row, 4));
                user.setPurchasedProductIds(getCellString(row, 5));
                if (user.getId() != null && !user.getId().isEmpty()) {
                    users.add(user);
                }
            }
        } catch (IOException e) {
            logger.severe("Error reading users: " + e.getMessage());
        }
        return users;
    }

    /**
     * Appends a new user row to users.xlsx
     */
    public synchronized void writeUser(User user) {
        try {
            Workbook workbook = openWorkbook(usersFile);
            if (workbook == null) return;
            Sheet sheet = workbook.getSheetAt(0);
            int lastRow = sheet.getLastRowNum() + 1;
            Row row = sheet.createRow(lastRow);
            row.createCell(0).setCellValue(user.getId());
            row.createCell(1).setCellValue(user.getName());
            row.createCell(2).setCellValue(user.getEmail());
            row.createCell(3).setCellValue(user.getPassword());
            row.createCell(4).setCellValue(user.getRole());
            row.createCell(5).setCellValue(user.getPurchasedProductIds() != null ? user.getPurchasedProductIds() : "");
            saveWorkbook(workbook, usersFile);
            workbook.close();
        } catch (IOException e) {
            logger.severe("Error writing user: " + e.getMessage());
        }
    }

    /**
     * Updates an existing user's purchasedProductIds in users.xlsx
     */
    public synchronized void updateUserPurchasedProducts(String userId, String purchasedProductIds) {
        try {
            Workbook workbook = openWorkbook(usersFile);
            if (workbook == null) return;
            Sheet sheet = workbook.getSheetAt(0);
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                if (userId.equals(getCellString(row, 0))) {
                    row.getCell(5).setCellValue(purchasedProductIds);
                    break;
                }
            }
            saveWorkbook(workbook, usersFile);
            workbook.close();
        } catch (IOException e) {
            logger.severe("Error updating user: " + e.getMessage());
        }
    }

    // ─────────────────────────────────────────
    // PRODUCT OPERATIONS
    // ─────────────────────────────────────────

    /**
     * Reads all products from products.xlsx
     */
    public synchronized List<Product> readAllProducts() {
        List<Product> products = new ArrayList<>();
        try (Workbook workbook = openWorkbook(productsFile)) {
            if (workbook == null) return products;
            Sheet sheet = workbook.getSheetAt(0);
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                Product product = new Product();
                product.setId(getCellString(row, 0));
                product.setName(getCellString(row, 1));
                product.setDescription(getCellString(row, 2));
                product.setPrice(getCellDouble(row, 3));
                product.setDiscount(getCellDouble(row, 4));
                product.setFinalPrice(getCellDouble(row, 5));
                product.setType(getCellString(row, 6));
                product.setFilePath(getCellString(row, 7));
                if (product.getId() != null && !product.getId().isEmpty()) {
                    products.add(product);
                }
            }
        } catch (IOException e) {
            logger.severe("Error reading products: " + e.getMessage());
        }
        return products;
    }

    /**
     * Appends a new product row to products.xlsx
     */
    public synchronized void writeProduct(Product product) {
        try {
            Workbook workbook = openWorkbook(productsFile);
            if (workbook == null) return;
            Sheet sheet = workbook.getSheetAt(0);
            int lastRow = sheet.getLastRowNum() + 1;
            Row row = sheet.createRow(lastRow);
            writeProductRow(row, product);
            saveWorkbook(workbook, productsFile);
            workbook.close();
        } catch (IOException e) {
            logger.severe("Error writing product: " + e.getMessage());
        }
    }

    /**
     * Updates an existing product in products.xlsx
     */
    public synchronized boolean updateProduct(Product product) {
        try {
            Workbook workbook = openWorkbook(productsFile);
            if (workbook == null) return false;
            Sheet sheet = workbook.getSheetAt(0);
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                if (product.getId().equals(getCellString(row, 0))) {
                    writeProductRow(row, product);
                    saveWorkbook(workbook, productsFile);
                    workbook.close();
                    return true;
                }
            }
            workbook.close();
        } catch (IOException e) {
            logger.severe("Error updating product: " + e.getMessage());
        }
        return false;
    }

    /**
     * Deletes a product from products.xlsx by ID (rewrites the file without that row)
     */
    public synchronized boolean deleteProduct(String productId) {
        try {
            Workbook workbook = openWorkbook(productsFile);
            if (workbook == null) return false;
            Sheet sheet = workbook.getSheetAt(0);
            int targetRow = -1;
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row != null && productId.equals(getCellString(row, 0))) {
                    targetRow = i;
                    break;
                }
            }
            if (targetRow == -1) {
                workbook.close();
                return false;
            }
            // Shift rows up
            sheet.removeRow(sheet.getRow(targetRow));
            if (targetRow < sheet.getLastRowNum()) {
                sheet.shiftRows(targetRow + 1, sheet.getLastRowNum(), -1);
            }
            saveWorkbook(workbook, productsFile);
            workbook.close();
            return true;
        } catch (IOException e) {
            logger.severe("Error deleting product: " + e.getMessage());
        }
        return false;
    }

    private void writeProductRow(Row row, Product product) {
        setCellValue(row, 0, product.getId());
        setCellValue(row, 1, product.getName());
        setCellValue(row, 2, product.getDescription());
        row.createCell(3).setCellValue(product.getPrice());
        row.createCell(4).setCellValue(product.getDiscount());
        row.createCell(5).setCellValue(product.getFinalPrice());
        setCellValue(row, 6, product.getType());
        setCellValue(row, 7, product.getFilePath());
    }

    // ─────────────────────────────────────────
    // PURCHASE OPERATIONS
    // ─────────────────────────────────────────

    /**
     * Reads all purchases from purchases.xlsx
     */
    public synchronized List<Purchase> readAllPurchases() {
        List<Purchase> purchases = new ArrayList<>();
        try (Workbook workbook = openWorkbook(purchasesFile)) {
            if (workbook == null) return purchases;
            Sheet sheet = workbook.getSheetAt(0);
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                Purchase purchase = new Purchase();
                purchase.setId(getCellString(row, 0));
                purchase.setUserId(getCellString(row, 1));
                purchase.setProductId(getCellString(row, 2));
                purchase.setOrderId(getCellString(row, 3));
                purchase.setPaymentId(getCellString(row, 4));
                purchase.setStatus(getCellString(row, 5));
                purchase.setTimestamp(getCellString(row, 6));
                if (purchase.getId() != null && !purchase.getId().isEmpty()) {
                    purchases.add(purchase);
                }
            }
        } catch (IOException e) {
            logger.severe("Error reading purchases: " + e.getMessage());
        }
        return purchases;
    }

    /**
     * Appends a new purchase row to purchases.xlsx
     */
    public synchronized void writePurchase(Purchase purchase) {
        try {
            Workbook workbook = openWorkbook(purchasesFile);
            if (workbook == null) return;
            Sheet sheet = workbook.getSheetAt(0);
            int lastRow = sheet.getLastRowNum() + 1;
            Row row = sheet.createRow(lastRow);
            row.createCell(0).setCellValue(purchase.getId());
            row.createCell(1).setCellValue(purchase.getUserId());
            row.createCell(2).setCellValue(purchase.getProductId());
            row.createCell(3).setCellValue(purchase.getOrderId());
            row.createCell(4).setCellValue(purchase.getPaymentId() != null ? purchase.getPaymentId() : "");
            row.createCell(5).setCellValue(purchase.getStatus());
            row.createCell(6).setCellValue(purchase.getTimestamp());
            saveWorkbook(workbook, purchasesFile);
            workbook.close();
        } catch (IOException e) {
            logger.severe("Error writing purchase: " + e.getMessage());
        }
    }

    /**
     * Updates a purchase's paymentId and status after payment verification
     */
    public synchronized boolean updatePurchaseStatus(String orderId, String paymentId, String status) {
        try {
            Workbook workbook = openWorkbook(purchasesFile);
            if (workbook == null) return false;
            Sheet sheet = workbook.getSheetAt(0);
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                if (orderId.equals(getCellString(row, 3))) { // orderId is column 3
                    row.getCell(4).setCellValue(paymentId);
                    row.getCell(5).setCellValue(status);
                    saveWorkbook(workbook, purchasesFile);
                    workbook.close();
                    return true;
                }
            }
            workbook.close();
        } catch (IOException e) {
            logger.severe("Error updating purchase status: " + e.getMessage());
        }
        return false;
    }

    // ─────────────────────────────────────────
    // HELPER METHODS
    // ─────────────────────────────────────────

    private Workbook openWorkbook(String filePath) {
        try {
            File file = new File(filePath);
            if (!file.exists()) {
                logger.warning("Excel file not found: " + filePath);
                return null;
            }
            return new XSSFWorkbook(new FileInputStream(file));
        } catch (IOException e) {
            logger.severe("Error opening workbook: " + filePath + " - " + e.getMessage());
            return null;
        }
    }

    private void saveWorkbook(Workbook workbook, String filePath) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(new File(filePath))) {
            workbook.write(fos);
        }
    }

    private String getCellString(Row row, int col) {
        Cell cell = row.getCell(col);
        if (cell == null) return "";
        switch (cell.getCellType()) {
            case STRING:  return cell.getStringCellValue().trim();
            case NUMERIC: return String.valueOf((long) cell.getNumericCellValue());
            case BOOLEAN: return String.valueOf(cell.getBooleanCellValue());
            default:      return "";
        }
    }

    private double getCellDouble(Row row, int col) {
        Cell cell = row.getCell(col);
        if (cell == null) return 0.0;
        switch (cell.getCellType()) {
            case NUMERIC: return cell.getNumericCellValue();
            case STRING:
                try { return Double.parseDouble(cell.getStringCellValue().trim()); }
                catch (NumberFormatException e) { return 0.0; }
            default: return 0.0;
        }
    }

    private void setCellValue(Row row, int col, String value) {
        Cell cell = row.getCell(col);
        if (cell == null) cell = row.createCell(col);
        cell.setCellValue(value != null ? value : "");
    }
}

