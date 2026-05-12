package com.example.lightswitch.adapters;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.Switch;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.example.lightswitch.R;
import com.example.lightswitch.models.Lightbulb;
import com.example.lightswitch.models.User;
import java.util.List;

/**
 * אדפטור (Adapter) ל-RecyclerView המציג רשימה מעורבת של משתמשים, חדרים ומכשירים.
 * משמש בעיקר במסך ה-ListActivity (מסך המנהל והמשתמש הרגיל).
 */
public class DeviceAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    // סוגי תצוגה שונים בתוך הרשימה
    private static final int TYPE_USER_HEADER = 0; // כותרת משתמש (עבור מנהל)
    private static final int TYPE_ROOM_HEADER = 1; // כותרת חדר
    private static final int TYPE_ITEM = 2;        // פריט נורה בודד

    private List<Object> items;
    private OnDeviceActionListener listener;

    /**
     * ממשק (Interface) לטיפול באירועים המתרחשים בתוך הפריטים ברשימה.
     */
    public interface OnDeviceActionListener {
        void onToggle(Lightbulb lightbulb, boolean isOn); // שינוי מצב הדלקה
        void onEdit(Lightbulb lightbulb);                  // עריכת נורה
        void onRgb(Lightbulb lightbulb);                   // שינוי צבע ובהירות
        void onDelete(Lightbulb lightbulb);                // מחיקת נורה
        void onEditRoom(String roomId, String currentName); // עריכת הגדרות חדר
        void onAddDeviceToRoom(String roomName);           // הוספת נורה לחדר
        void onUserHeaderClick(User user);                 // לחיצה על כותרת משתמש (לפתיחת החדרים שלו)
    }

    public DeviceAdapter(List<Object> items, OnDeviceActionListener listener) {
        this.items = items;
        this.listener = listener;
    }

    /**
     * קביעת סוג התצוגה לפי סוג האובייקט במיקום הנוכחי ברשימה.
     */
    @Override
    public int getItemViewType(int position) {
        Object item = items.get(position);
        if (item instanceof User) return TYPE_USER_HEADER;
        if (item instanceof String) return TYPE_ROOM_HEADER;
        return TYPE_ITEM;
    }

    /**
     * יצירת ה-ViewHolder המתאים (Layout) לפי סוג הפריט.
     */
    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        if (viewType == TYPE_USER_HEADER) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_user_header, parent, false);
            return new UserViewHolder(v);
        } else if (viewType == TYPE_ROOM_HEADER) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_room_header, parent, false);
            return new HeaderViewHolder(v);
        } else {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_device, parent, false);
            return new DeviceViewHolder(v);
        }
    }

    /**
     * חיבור הנתונים לתצוגה בכל שורה ברשימה.
     */
    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        int type = getItemViewType(position);
        if (type == TYPE_USER_HEADER) {
            // טיפול בשורת משתמש (למנהל)
            User user = (User) items.get(position);
            UserViewHolder h = (UserViewHolder) holder;
            h.tvName.setText(user.getName());
            h.ivExpand.setRotation(user.isExpanded() ? 180f : 0f); // סיבוב האייקון לפי מצב פתוח/סגור
            h.itemView.setOnClickListener(v -> listener.onUserHeaderClick(user));
        } else if (type == TYPE_ROOM_HEADER) {
            // טיפול בשורת כותרת חדר
            String roomName = (String) items.get(position);
            HeaderViewHolder h = (HeaderViewHolder) holder;
            h.tvRoomName.setText(roomName);
            h.btnEditRoom.setOnClickListener(v -> listener.onEditRoom(roomName.toLowerCase().replace(" ", "_"), roomName));
            h.btnAddDevice.setOnClickListener(v -> listener.onAddDeviceToRoom(roomName));
        } else {
            // טיפול בשורת נורה
            Lightbulb bulb = (Lightbulb) items.get(position);
            DeviceViewHolder d = (DeviceViewHolder) holder;
            int primaryColor = ContextCompat.getColor(d.itemView.getContext(), R.color.brand_primary);
            int inactiveColor = Color.parseColor("#AAAAAA");
            
            d.tvName.setText(bulb.getName());
            d.tvStatus.setText(bulb.isOn() ? "דולק" : "כבוי");
            d.tvStatus.setTextColor(bulb.isOn() ? primaryColor : inactiveColor);
            
            // עדכון צבע אייקון הנורה לפי המצב והצבע שנבחר
            if (bulb.isOn()) {
                if (bulb.getColor() != null && !bulb.getColor().isEmpty()) {
                    try { d.imgBulb.setColorFilter(Color.parseColor(bulb.getColor())); }
                    catch (Exception e) { d.imgBulb.setColorFilter(primaryColor); }
                } else d.imgBulb.setColorFilter(primaryColor);
            } else d.imgBulb.setColorFilter(Color.parseColor("#555555"));
            
            // הגדרת המתג (Switch)
            d.switchDevice.setOnCheckedChangeListener(null); // ניקוי מאזין קודם כדי למנוע באגים בזמן גלילה
            d.switchDevice.setChecked(bulb.isOn());
            d.switchDevice.setThumbTintList(android.content.res.ColorStateList.valueOf(bulb.isOn() ? primaryColor : inactiveColor));
            d.switchDevice.setOnCheckedChangeListener((bv, isChecked) -> listener.onToggle(bulb, isChecked));
            
            // הגדרת כפתורי הפעולה
            d.btnEdit.setOnClickListener(v -> listener.onEdit(bulb));
            d.btnRgb.setOnClickListener(v -> listener.onRgb(bulb));
            d.btnDelete.setOnClickListener(v -> listener.onDelete(bulb));
            d.btnRgb.setColorFilter(primaryColor);
        }
    }

    @Override
    public int getItemCount() { return items.size(); }

    // מחלקות ViewHolder המחזיקות הפניות לרכיבי ה-UI של כל סוג שורה

    static class UserViewHolder extends RecyclerView.ViewHolder {
        TextView tvName; ImageView ivExpand;
        public UserViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvUserName);
            ivExpand = itemView.findViewById(R.id.ivExpandIcon);
        }
    }

    static class HeaderViewHolder extends RecyclerView.ViewHolder {
        TextView tvRoomName; ImageView btnEditRoom, btnAddDevice;
        public HeaderViewHolder(@NonNull View itemView) {
            super(itemView);
            tvRoomName = itemView.findViewById(R.id.tvHeaderRoomName);
            btnEditRoom = itemView.findViewById(R.id.btnEditRoom);
            btnAddDevice = itemView.findViewById(R.id.btnAddDeviceToRoom);
        }
    }

    static class DeviceViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvStatus; ImageView imgBulb, btnEdit, btnRgb, btnDelete; Switch switchDevice;
        public DeviceViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvDeviceName);
            tvStatus = itemView.findViewById(R.id.tvDeviceStatus);
            imgBulb = itemView.findViewById(R.id.imgBulb);
            btnEdit = itemView.findViewById(R.id.btnEditDevice);
            btnRgb = itemView.findViewById(R.id.btnRgbDevice);
            btnDelete = itemView.findViewById(R.id.btnDeleteDevice);
            switchDevice = itemView.findViewById(R.id.switchDevice);
        }
    }
}