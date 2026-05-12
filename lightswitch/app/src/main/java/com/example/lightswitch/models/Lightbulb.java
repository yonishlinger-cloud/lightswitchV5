package com.example.lightswitch.models;

/**
 * מחלקת מודל המייצגת נורה (Lightbulb) במערכת.
 * אובייקטים ממחלקה זו נשמרים ב-Firestore ומשמשים להצגת נתוני הנורה באפליקציה.
 */
public class Lightbulb {
    private String id;               // מזהה ייחודי של הנורה
    private String name;             // שם הנורה (למשל "נורת תקרה")
    private boolean on;              // האם הנורה דולקת (true) או כבויה (false)
    private String roomId;           // המזהה של החדר אליו הנורה שייכת
    private String ownerId;          // ה-UID של המשתמש בעל הנורה (חשוב עבור ניהול מנהל)
    private String scheduleTime;     // זמן לכיבוי אוטומטי בפורמט "HH:mm"
    private boolean scheduleEnabled; // האם התזמון לכיבוי אוטומטי מופעל
    private String color;            // צבע הנורה בפורמט HEX (למשל "#FFFFFF")
    private int brightness;          // עוצמת בהירות (0-100)

    /**
     * בנאי ריק הנדרש על ידי Firebase לצורך המרת נתונים (Deserialization).
     */
    public Lightbulb() {
    }

    /**
     * בנאי ליצירת נורה חדשה עם ערכי בסיס.
     */
    public Lightbulb(String id, String name, boolean on, String roomId, String ownerId) {
        this.id = id;
        this.name = name;
        this.on = on;
        this.roomId = roomId;
        this.ownerId = ownerId;
        this.scheduleEnabled = false;
        this.color = "#FFFFFF"; // צבע ברירת מחדל: לבן
        this.brightness = 100;  // בהירות מקסימלית כברירת מחדל
    }

    // Getters ו-Setters - משמשים לגישה ועדכון של נתוני האובייקט
    
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public boolean isOn() { return on; }
    public void setOn(boolean on) { this.on = on; }
    public String getRoomId() { return roomId; }
    public void setRoomId(String roomId) { this.roomId = roomId; }
    public String getOwnerId() { return ownerId; }
    public void setOwnerId(String ownerId) { this.ownerId = ownerId; }
    public String getScheduleTime() { return scheduleTime; }
    public void setScheduleTime(String scheduleTime) { this.scheduleTime = scheduleTime; }
    public boolean isScheduleEnabled() { return scheduleEnabled; }
    public void setScheduleEnabled(boolean scheduleEnabled) { this.scheduleEnabled = scheduleEnabled; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
    public int getBrightness() { return brightness; }
    public void setBrightness(int brightness) { this.brightness = brightness; }
}