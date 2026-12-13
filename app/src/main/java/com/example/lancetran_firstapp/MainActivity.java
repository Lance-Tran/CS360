package com.example.lancetran_firstapp;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private static final int MIN_PASSWORD_LENGTH = 8;

    private EditText editUsername;
    private EditText editPassword;
    private Button buttonLogin;
    private Button buttonCreateAccount;
    private DatabaseHelper dbHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Initialize Database Helper
        dbHelper = new DatabaseHelper(this);

        // Link Views from activity_main.xml
        editUsername = findViewById(R.id.editUsername);
        editPassword = findViewById(R.id.editPassword);
        buttonLogin = findViewById(R.id.buttonLogin);
        buttonCreateAccount = findViewById(R.id.buttonCreateAccount);

        // Login Action
        buttonLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handleLogin();
            }
        });

        // Register Action
        buttonCreateAccount.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handleRegistration();
            }
        });
    }

    private void handleLogin() {
        editUsername.setError(null);
        editPassword.setError(null);

        String username = editUsername.getText().toString().trim();
        String password = editPassword.getText().toString();

        if (TextUtils.isEmpty(username)) {
            editUsername.setError("Username is required");
            editUsername.requestFocus();
            return;
        }
        if (TextUtils.isEmpty(password)) {
            editPassword.setError("Password is required");
            editPassword.requestFocus();
            return;
        }

        boolean isValid = dbHelper.checkUserCredentials(username, password);
        if (isValid) {
            editPassword.setText("");
            Toast.makeText(this, "Login successful!", Toast.LENGTH_SHORT).show();
            navigateToDisplayActivity();
        } else {
            editPassword.setError("Invalid username or password");
            Toast.makeText(this, "Invalid credentials. Try again or create an account.", Toast.LENGTH_LONG).show();
        }
    }

    private void handleRegistration() {
        editUsername.setError(null);
        editPassword.setError(null);

        String username = editUsername.getText().toString().trim();
        String password = editPassword.getText().toString();

        if (TextUtils.isEmpty(username)) {
            editUsername.setError("Username is required");
            editUsername.requestFocus();
            return;
        }
        if (username.length() < 3) {
            editUsername.setError("Username must be at least 3 characters");
            editUsername.requestFocus();
            return;
        }
        if (!isPasswordComplex(password)) {
            editPassword.setError("Use 8+ chars with uppercase, lowercase, and a number");
            editPassword.requestFocus();
            Toast.makeText(this, "Password must be at least 8 characters and include uppercase, lowercase, and a digit.", Toast.LENGTH_LONG).show();
            return;
        }

        if (dbHelper.checkUserExists(username)) {
            editUsername.setError("Username already taken");
            editUsername.requestFocus();
            Toast.makeText(this, "Username already exists. Please log in.", Toast.LENGTH_SHORT).show();
            return;
        }

        boolean isRegistered = dbHelper.registerUser(username, password);
        if (isRegistered) {
            editPassword.setText("");
            Toast.makeText(this, "Account created! Logging in...", Toast.LENGTH_SHORT).show();
            navigateToDisplayActivity();
        } else {
            Toast.makeText(this, "Registration failed. Please try again.", Toast.LENGTH_SHORT).show();
        }
    }

    // Validates password complexity in memory immediately prior to PBKDF2 hashing
    private boolean isPasswordComplex(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            return false;
        }
        boolean hasUpper = false;
        boolean hasLower = false;
        boolean hasDigit = false;
        for (int i = 0; i < password.length(); i++) {
            char c = password.charAt(i);
            if (Character.isUpperCase(c)) {
                hasUpper = true;
            } else if (Character.isLowerCase(c)) {
                hasLower = true;
            } else if (Character.isDigit(c)) {
                hasDigit = true;
            }
        }
        return hasUpper && hasLower && hasDigit;
    }

    private void navigateToDisplayActivity() {
        Intent intent = new Intent(MainActivity.this, DisplayActivity.class);
        startActivity(intent);
        finish();
    }
}