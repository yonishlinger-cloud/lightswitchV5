package com.example.lightswitch.models;

import java.util.List;

/**
 * מחלקת מודל המייצגת משתמש (User) במערכת.
 */
public class User {
    private String uid;       // מזהה ייחודי של המשתמש מ-Firebase Auth
    private String name;      // שם המשתמש
    private String email;     // כתובת האימייל של המשתמש
    private boolean isAdmin;  // האם למשתמש יש הרשאות מנהל (Admin)
    private boolean expanded = false; // משתנה עזר לשימוש ב-UI של המנהל (לפתיחת/סגירת רשימת החדרים)

    /**
     * בנאי ריק הנדרש על ידי Firebase.
     */
    public User() {}

    /**
     * בנאי ליצירת משתמש חדש.
     */
    public User(String uid, String name, String email) {
        this.uid = uid;
        this.name = name;
        this.email = email;
        this.isAdmin = false; // כברירת מחדל, משתמש חדש אינו מנהל
    }

    // Getters ו-Setters
    
    public String getUid() { return uid; }
    public void setUid(String uid) { this.uid = uid; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public boolean isAdmin() { return isAdmin; }
    public void setAdmin(boolean admin) { isAdmin = admin; }
    public boolean isExpanded() { return expanded; }
    public void setExpanded(boolean expanded) { this.expanded = expanded; }
}