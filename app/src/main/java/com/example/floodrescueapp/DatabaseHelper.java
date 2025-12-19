package com.example.floodrescueapp;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;
import java.util.List;

/**
 * Enhanced DatabaseHelper for offline mode
 * Stores reports locally when no internet connection
 * Syncs to Firebase when connection is restored
 */
public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "flood_rescue.db";
    private static final int DATABASE_VERSION = 1;

    // Table and columns
    private static final String TABLE_REPORTS = "reports";
    private static final String COLUMN_ID = "id";
    private static final String COLUMN_USER_ID = "userId";
    private static final String COLUMN_NAME = "name";
    private static final String COLUMN_PHONE = "phone";
    private static final String COLUMN_LAT = "latitude";
    private static final String COLUMN_LON = "longitude";
    private static final String COLUMN_STATUS = "status";
    private static final String COLUMN_TIMESTAMP = "timestamp";

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        String createTable = "CREATE TABLE " + TABLE_REPORTS + " (" +
                COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COLUMN_USER_ID + " TEXT, " +
                COLUMN_NAME + " TEXT, " +
                COLUMN_PHONE + " TEXT, " +
                COLUMN_LAT + " REAL, " +
                COLUMN_LON + " REAL, " +
                COLUMN_STATUS + " TEXT, " +
                COLUMN_TIMESTAMP + " INTEGER)";
        db.execSQL(createTable);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_REPORTS);
        onCreate(db);
    }

    /**
     * Insert a report into local database
     */
    public long insertReport(Report report) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COLUMN_USER_ID, report.userId);
        values.put(COLUMN_NAME, report.name);
        values.put(COLUMN_PHONE, report.phone);
        values.put(COLUMN_LAT, report.latitude);
        values.put(COLUMN_LON, report.longitude);
        values.put(COLUMN_STATUS, report.status);
        values.put(COLUMN_TIMESTAMP, report.timestamp);

        long id = db.insert(TABLE_REPORTS, null, values);
        db.close();
        return id;
    }

    /**
     * Get all reports from local database
     */
    public List<Report> getAllReports() {
        List<Report> reports = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();

        String query = "SELECT * FROM " + TABLE_REPORTS + " ORDER BY " + COLUMN_TIMESTAMP + " DESC";
        Cursor cursor = db.rawQuery(query, null);

        if (cursor.moveToFirst()) {
            do {
                Report report = new Report();
                report.userId = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_USER_ID));
                report.name = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_NAME));
                report.phone = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_PHONE));
                report.latitude = cursor.getDouble(cursor.getColumnIndexOrThrow(COLUMN_LAT));
                report.longitude = cursor.getDouble(cursor.getColumnIndexOrThrow(COLUMN_LON));
                report.status = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_STATUS));
                report.timestamp = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_TIMESTAMP));

                reports.add(report);
            } while (cursor.moveToNext());
        }

        cursor.close();
        db.close();
        return reports;
    }

    /**
     * Get a specific report by ID
     */
    public Report getReportById(long id) {
        SQLiteDatabase db = this.getReadableDatabase();
        Report report = null;

        String query = "SELECT * FROM " + TABLE_REPORTS + " WHERE " + COLUMN_ID + " = ?";
        Cursor cursor = db.rawQuery(query, new String[]{String.valueOf(id)});

        if (cursor.moveToFirst()) {
            report = new Report();
            report.userId = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_USER_ID));
            report.name = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_NAME));
            report.phone = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_PHONE));
            report.latitude = cursor.getDouble(cursor.getColumnIndexOrThrow(COLUMN_LAT));
            report.longitude = cursor.getDouble(cursor.getColumnIndexOrThrow(COLUMN_LON));
            report.status = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_STATUS));
            report.timestamp = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_TIMESTAMP));
        }

        cursor.close();
        db.close();
        return report;
    }

    /**
     * Get count of all reports
     */
    public int getReportsCount() {
        SQLiteDatabase db = this.getReadableDatabase();
        String query = "SELECT COUNT(*) FROM " + TABLE_REPORTS;
        Cursor cursor = db.rawQuery(query, null);

        int count = 0;
        if (cursor.moveToFirst()) {
            count = cursor.getInt(0);
        }

        cursor.close();
        db.close();
        return count;
    }

    /**
     * Delete a report by ID
     */
    public int deleteReport(long id) {
        SQLiteDatabase db = this.getWritableDatabase();
        int result = db.delete(TABLE_REPORTS, COLUMN_ID + " = ?",
                new String[]{String.valueOf(id)});
        db.close();
        return result;
    }

    /**
     * Delete all reports (use after syncing to Firebase)
     */
    public int deleteAllReports() {
        SQLiteDatabase db = this.getWritableDatabase();
        int result = db.delete(TABLE_REPORTS, null, null);
        db.close();
        return result;
    }

    /**
     * Update report status
     */
    public int updateReportStatus(long id, String status) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COLUMN_STATUS, status);

        int result = db.update(TABLE_REPORTS, values, COLUMN_ID + " = ?",
                new String[]{String.valueOf(id)});
        db.close();
        return result;
    }

    /**
     * Check if table has any records
     */
    public boolean hasReports() {
        return getReportsCount() > 0;
    }

    /**
     * Get reports by status
     */
    public List<Report> getReportsByStatus(String status) {
        List<Report> reports = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();

        String query = "SELECT * FROM " + TABLE_REPORTS + " WHERE " + COLUMN_STATUS + " = ? ORDER BY " + COLUMN_TIMESTAMP + " DESC";
        Cursor cursor = db.rawQuery(query, new String[]{status});

        if (cursor.moveToFirst()) {
            do {
                Report report = new Report();
                report.userId = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_USER_ID));
                report.name = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_NAME));
                report.phone = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_PHONE));
                report.latitude = cursor.getDouble(cursor.getColumnIndexOrThrow(COLUMN_LAT));
                report.longitude = cursor.getDouble(cursor.getColumnIndexOrThrow(COLUMN_LON));
                report.status = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_STATUS));
                report.timestamp = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_TIMESTAMP));

                reports.add(report);
            } while (cursor.moveToNext());
        }

        cursor.close();
        db.close();
        return reports;
    }
}