package com.example.lightswitch.models;

/**
 * מחלקת מודל המייצגת חדר (Room) במערכת.
 * חדר משמש כקבוצה המכילה נורות.
 */
public class Room {
    private String id;               // מזהה ייחודי של החדר (בדרך כלל שם בפורמט lowercase_with_underscores)
    private String name;             // שם התצוגה של החדר (למשל "סלון")
    private String ownerId;          // ה-UID של המשתמש בעל החדר
    private String scheduleTime;     // זמן לכיבוי אוטומטי של *כל* הנורות בחדר
    private boolean scheduleEnabled; // האם תזמון החדר מופעל

    /**
     * בנאי ריק הנדרש על ידי Firebase.
     */
    public Room() {
    }

    /**
     * בנאי ליצירת חדר חדש.
     */
    public Room(String id, String name) {
        this.id = id;
        this.name = name;
        this.scheduleEnabled = false;
    }

    // Getters ו-Setters
    
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getOwnerId() { return ownerId; }
    public void setOwnerId(String ownerId) { this.ownerId = ownerId; }
    public String getScheduleTime() { return scheduleTime; }
    public void setScheduleTime(String scheduleTime) { this.scheduleTime = scheduleTime; }
    public boolean isScheduleEnabled() { return scheduleEnabled; }
    public void setScheduleEnabled(boolean scheduleEnabled) { this.scheduleEnabled = scheduleEnabled; }
}