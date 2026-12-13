package com.example.lancetran_firstapp;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.util.Base64;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class DatabaseHelper extends SQLiteOpenHelper {

    // Database Configuration
    private static final String DATABASE_NAME = "InventoryApp.db";
    private static final int DATABASE_VERSION = 2;

    // PBKDF2 Cryptographic Configuration
    private static final String HASH_ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int SALT_BYTES = 16;
    private static final int HASH_BITS = 256;
    private static final int ITERATIONS = 65536;

    // Users Table
    public static final String TABLE_USERS = "users";
    public static final String COL_USER_ID = "user_id";
    public static final String COL_USERNAME = "username";
    public static final String COL_PASSWORD = "password";
    public static final String COL_SALT = "password_salt";

    // Inventory Items Table
    public static final String TABLE_ITEMS = "inventory_items";
    public static final String COL_ITEM_ID = "item_id";
    public static final String COL_ITEM_NAME = "item_name";
    public static final String COL_SKU = "sku";
    public static final String COL_LOCATION = "storage_location";
    public static final String COL_QUANTITY = "quantity";
    public static final String COL_NOTES = "notes";

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        String createUsersTable = "CREATE TABLE " + TABLE_USERS + " (" +
                COL_USER_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_USERNAME + " TEXT UNIQUE, " +
                COL_PASSWORD + " TEXT, " +
                COL_SALT + " TEXT)";
        db.execSQL(createUsersTable);

        String createItemsTable = "CREATE TABLE " + TABLE_ITEMS + " (" +
                COL_ITEM_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_ITEM_NAME + " TEXT, " +
                COL_SKU + " TEXT, " +
                COL_LOCATION + " TEXT, " +
                COL_QUANTITY + " INTEGER, " +
                COL_NOTES + " TEXT)";
        db.execSQL(createItemsTable);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_USERS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_ITEMS);
        onCreate(db);
    }

    // ==========================================
    // Cryptographic Helpers (Salted PBKDF2)
    // ==========================================

    private byte[] generateSalt() {
        byte[] salt = new byte[SALT_BYTES];
        new SecureRandom().nextBytes(salt);
        return salt;
    }

    private byte[] hashPassword(char[] passwordChars, byte[] salt) {
        PBEKeySpec spec = new PBEKeySpec(passwordChars, salt, ITERATIONS, HASH_BITS);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(HASH_ALGORITHM);
            return factory.generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException("PBKDF2 key derivation failed", e);
        } finally {
            spec.clearPassword();
        }
    }

    // ==========================================
    // Authentication Operations
    // ==========================================

    public boolean registerUser(String username, String password) {
        if (username == null || username.trim().isEmpty() || password == null || password.isEmpty()) {
            return false;
        }
        char[] passwordChars = password.toCharArray();
        try {
            byte[] salt = generateSalt();
            byte[] hash = hashPassword(passwordChars, salt);

            SQLiteDatabase db = this.getWritableDatabase();
            ContentValues cv = new ContentValues();
            cv.put(COL_USERNAME, username.trim());
            cv.put(COL_PASSWORD, Base64.encodeToString(hash, Base64.NO_WRAP));
            cv.put(COL_SALT, Base64.encodeToString(salt, Base64.NO_WRAP));
            long result = db.insert(TABLE_USERS, null, cv);
            return result != -1;
        } finally {
            Arrays.fill(passwordChars, '\0');
        }
    }

    public boolean checkUserCredentials(String username, String password) {
        if (username == null || password == null) {
            return false;
        }
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = null;
        char[] passwordChars = password.toCharArray();
        try {
            cursor = db.query(TABLE_USERS, new String[]{COL_PASSWORD, COL_SALT},
                    COL_USERNAME + "=?",
                    new String[]{username.trim()}, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                String storedHashB64 = cursor.getString(cursor.getColumnIndexOrThrow(COL_PASSWORD));
                String storedSaltB64 = cursor.getString(cursor.getColumnIndexOrThrow(COL_SALT));
                if (storedHashB64 == null || storedSaltB64 == null) {
                    return false;
                }
                byte[] storedHash = Base64.decode(storedHashB64, Base64.NO_WRAP);
                byte[] storedSalt = Base64.decode(storedSaltB64, Base64.NO_WRAP);
                byte[] candidateHash = hashPassword(passwordChars, storedSalt);
                return MessageDigest.isEqual(storedHash, candidateHash);
            }
            return false;
        } finally {
            Arrays.fill(passwordChars, '\0');
            if (cursor != null) {
                cursor.close();
            }
        }
    }

    public boolean checkUserExists(String username) {
        if (username == null) {
            return false;
        }
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = null;
        try {
            cursor = db.query(TABLE_USERS, new String[]{COL_USER_ID},
                    COL_USERNAME + "=?",
                    new String[]{username.trim()}, null, null, null);
            return (cursor != null && cursor.getCount() > 0);
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
    }

    // ==========================================
    // Inventory CRUD Operations
    // ==========================================

    public boolean insertItem(String name, String sku, String location, int quantity, String notes) {
        if (name == null || name.trim().isEmpty() || quantity < 0) {
            return false;
        }
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_ITEM_NAME, name.trim());
        cv.put(COL_SKU, sku != null ? sku.trim() : "N/A");
        cv.put(COL_LOCATION, (location != null && !location.trim().isEmpty()) ? location.trim() : "General");
        cv.put(COL_QUANTITY, Math.max(0, quantity));
        cv.put(COL_NOTES, notes != null ? notes.trim() : "");
        long result = db.insert(TABLE_ITEMS, null, cv);
        return result != -1;
    }

    // Encapsulates Cursor lifecycle inside try-finally to prevent resource leaks
    public List<InventoryItem> getAllInventoryItems() {
        List<InventoryItem> items = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = null;
        try {
            cursor = db.rawQuery("SELECT * FROM " + TABLE_ITEMS + " ORDER BY " + COL_ITEM_ID + " DESC", null);
            if (cursor != null && cursor.moveToFirst()) {
                do {
                    int id = cursor.getInt(cursor.getColumnIndexOrThrow(COL_ITEM_ID));
                    String name = cursor.getString(cursor.getColumnIndexOrThrow(COL_ITEM_NAME));
                    String sku = cursor.getString(cursor.getColumnIndexOrThrow(COL_SKU));
                    String location = cursor.getString(cursor.getColumnIndexOrThrow(COL_LOCATION));
                    int qty = cursor.getInt(cursor.getColumnIndexOrThrow(COL_QUANTITY));
                    String notes = cursor.getString(cursor.getColumnIndexOrThrow(COL_NOTES));

                    items.add(new InventoryItem(id, name, sku, location, qty, notes));
                } while (cursor.moveToNext());
            }
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return items;
    }

    public boolean updateItemQuantity(int itemId, int newQuantity) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_QUANTITY, Math.max(0, newQuantity));
        int rows = db.update(TABLE_ITEMS, cv, COL_ITEM_ID + "=?", new String[]{String.valueOf(itemId)});
        return rows > 0;
    }

    public boolean updateItemDetails(int itemId, String name, String sku, String location, int quantity, String notes) {
        if (name == null || name.trim().isEmpty() || quantity < 0) {
            return false;
        }
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_ITEM_NAME, name.trim());
        cv.put(COL_SKU, sku != null ? sku.trim() : "N/A");
        cv.put(COL_LOCATION, (location != null && !location.trim().isEmpty()) ? location.trim() : "General");
        cv.put(COL_QUANTITY, Math.max(0, quantity));
        cv.put(COL_NOTES, notes != null ? notes.trim() : "");
        int rows = db.update(TABLE_ITEMS, cv, COL_ITEM_ID + "=?", new String[]{String.valueOf(itemId)});
        return rows > 0;
    }

    public boolean deleteItem(int itemId) {
        SQLiteDatabase db = this.getWritableDatabase();
        int rows = db.delete(TABLE_ITEMS, COL_ITEM_ID + "=?", new String[]{String.valueOf(itemId)});
        return rows > 0;
    }
}