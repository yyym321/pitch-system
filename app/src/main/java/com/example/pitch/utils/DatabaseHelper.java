package com.example.pitch.utils;

import android.annotation.SuppressLint;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.util.Log;

import com.example.pitch.pojo.Workflow;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "UartData.db";
    public static final String TABLE_NAME = "uart_data";
    public static final String COLUMN_ID = "id";
    public static final String COLUMN_PORT_NAME  = "port_name";
    public static final String COLUMN_DATA = "data";
    public static final String COLUMN_TIMESTAMP = "timestamp";
    // Workflow 表相关常量
    public static final String TABLE_WORKFLOW = "workflow";
    public static final String COLUMN_WORKFLOW_ID = "id";
    public static final String COLUMN_WORKFLOW_NAME = "name";
    public static final String COLUMN_WORKFLOW_API_KEY = "api_key";
    public static final String COLUMN_WORKFLOW_CREATED_TIME = "created_time";
    // 错误代码表相关常量
    public static final String TABLE_ERROR_CODES = "error_codes";
    public static final String COLUMN_ERROR_ID = "id";
    public static final String COLUMN_ERROR_CODE = "error_code";
    public static final String COLUMN_ERROR_MEANING = "meaning";

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, 5);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        // 创建 uart_data 表
        String CREATE_TABLE = "CREATE TABLE " + TABLE_NAME + "("
                + COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT,"
                + COLUMN_PORT_NAME + " TEXT,"
                + COLUMN_DATA + " TEXT,"
                + COLUMN_TIMESTAMP + " TIMESTAMP DEFAULT CURRENT_TIMESTAMP)";
        db.execSQL(CREATE_TABLE);
        // 创建 workflow 表
        String CREATE_WORKFLOW_TABLE = "CREATE TABLE " + TABLE_WORKFLOW + "("
                + COLUMN_WORKFLOW_ID + " INTEGER PRIMARY KEY AUTOINCREMENT,"
                + COLUMN_WORKFLOW_NAME + " TEXT,"
                + COLUMN_WORKFLOW_API_KEY + " TEXT,"
                + COLUMN_WORKFLOW_CREATED_TIME + " INTEGER)";
        db.execSQL(CREATE_WORKFLOW_TABLE);
        // 创建错误代码表
        String CREATE_ERROR_CODES_TABLE = "CREATE TABLE " + TABLE_ERROR_CODES + "("
                + COLUMN_ERROR_ID + " INTEGER PRIMARY KEY AUTOINCREMENT,"
                + COLUMN_ERROR_CODE + " TEXT UNIQUE NOT NULL,"
                + COLUMN_ERROR_MEANING + " TEXT NOT NULL)";
        db.execSQL(CREATE_ERROR_CODES_TABLE);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 3) {
            // 检查列是否已经存在
            String query = "PRAGMA table_info(" + TABLE_NAME + ");";
            Cursor cursor = db.rawQuery(query, null);
            boolean columnExists = false;

            if (cursor != null) {
                while (cursor.moveToNext()) {
                    @SuppressLint("Range") String columnName = cursor.getString(cursor.getColumnIndex("name"));
                    if (COLUMN_PORT_NAME.equals(columnName)) {
                        columnExists = true;
                        break;
                    }
                }
                cursor.close();
            }

            // 如果列不存在，则添加列
            if (!columnExists) {
                db.execSQL("ALTER TABLE " + TABLE_NAME + " ADD COLUMN " + COLUMN_PORT_NAME + " TEXT");
            }
        }
        if (oldVersion < 4) {
            // 创建 workflow 表
            String CREATE_WORKFLOW_TABLE = "CREATE TABLE " + TABLE_WORKFLOW + "("
                    + COLUMN_WORKFLOW_ID + " INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + COLUMN_WORKFLOW_NAME + " TEXT,"
                    + COLUMN_WORKFLOW_API_KEY + " TEXT,"
                    + COLUMN_WORKFLOW_CREATED_TIME + " INTEGER)";
            db.execSQL(CREATE_WORKFLOW_TABLE);
        }
        if (oldVersion < 5) {
            // 创建错误代码表
            String CREATE_ERROR_CODES_TABLE = "CREATE TABLE " + TABLE_ERROR_CODES + "("
                    + COLUMN_ERROR_ID + " INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + COLUMN_ERROR_CODE + " TEXT UNIQUE NOT NULL,"
                    + COLUMN_ERROR_MEANING + " TEXT NOT NULL)";
            db.execSQL(CREATE_ERROR_CODES_TABLE);
        }
    }

    public void insertData(String data,String portName) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COLUMN_PORT_NAME,portName);
        values.put(COLUMN_DATA, data);
        db.insert(TABLE_NAME, null, values);
        db.close();
    }

    public Cursor getAllData() {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.rawQuery("SELECT * FROM " + TABLE_NAME + " ORDER BY " + COLUMN_ID + " ASC", null);
    }

    public Cursor getDateByTime(String startDate, String endDate) {
        SQLiteDatabase db = this.getReadableDatabase();
        String selection = COLUMN_TIMESTAMP + " BETWEEN ? AND ?";
        String[] selectionArgs = new String[2];
        if (startDate != null && !startDate.isEmpty() && endDate != null && !endDate.isEmpty()) {
            selectionArgs[0] = startDate;
            selectionArgs[1] = endDate;
        } else if (startDate != null && !startDate.isEmpty()) {
            selection = COLUMN_TIMESTAMP + " >= ?";
            selectionArgs = new String[]{startDate};
        } else if (endDate != null && !endDate.isEmpty()) {
            selection = COLUMN_TIMESTAMP + " <= ?";
            selectionArgs = new String[]{endDate};
        }
        return db.query(TABLE_NAME, null, selection, selectionArgs, null, null, COLUMN_ID + " ASC");
    }


    // 批量删除方法
    public void deleteData(List<Integer> ids) {
        SQLiteDatabase db = this.getWritableDatabase();
        for (int id : ids) {
            db.delete(TABLE_NAME, COLUMN_ID + " = ?", new String[]{String.valueOf(id)});
        }
        db.close();
    }

    public Cursor getPaginatedData(String startDate, String endDate, int offset, int limit, String selection, String[] selectionArgs) {
        SQLiteDatabase db = this.getReadableDatabase();
        String query = "SELECT * FROM " + TABLE_NAME;
        if (selection != null) {
            query += " WHERE " + selection;
        }
        query += " ORDER BY " + COLUMN_ID + " ASC LIMIT " + limit + " OFFSET " + offset;

        Log.d("DatabaseHelper", "Executing query: " + query);

        return db.rawQuery(query, selectionArgs);
    }

    // 新增：根据状态查询数据的通用方法
    public Cursor getDataByStatus(String startDate, String endDate, String portName, String dataStatus, int offset, int limit) {
        SQLiteDatabase db = this.getReadableDatabase();

        List<String> whereClauses = new ArrayList<>();
        List<String> whereArgs = new ArrayList<>();

        // 日期条件
        if (startDate != null && !startDate.isEmpty()) {
            whereClauses.add(COLUMN_TIMESTAMP + " >= ?");
            whereArgs.add(startDate);
        }
        if (endDate != null && !endDate.isEmpty()) {
            whereClauses.add(COLUMN_TIMESTAMP + " <= ?");
            whereArgs.add(endDate);
        }

        // 端口名条件
        if (portName != null && !portName.isEmpty() && !portName.equals("全部")) {
            whereClauses.add(COLUMN_PORT_NAME + " = ?");
            whereArgs.add(portName);
        }

        // 数据状态条件
        if (dataStatus != null && !dataStatus.isEmpty() && !dataStatus.equals("全部")) {
            if (dataStatus.equals("发送")) {
                whereClauses.add(COLUMN_DATA + " LIKE ?");
                whereArgs.add("[发送%");
            } else if (dataStatus.equals("接收")) {
                whereClauses.add(COLUMN_DATA + " LIKE ?");
                whereArgs.add("[接收%");
            }
        }

        // 构建查询语句
        StringBuilder queryBuilder = new StringBuilder("SELECT * FROM " + TABLE_NAME);

        if (!whereClauses.isEmpty()) {
            queryBuilder.append(" WHERE ");
            for (int i = 0; i < whereClauses.size(); i++) {
                if (i > 0) {
                    queryBuilder.append(" AND ");
                }
                queryBuilder.append(whereClauses.get(i));
            }
        }

        queryBuilder.append(" ORDER BY ").append(COLUMN_ID).append(" ASC");

        // 分页
        if (limit > 0) {
            queryBuilder.append(" LIMIT ").append(limit);
            if (offset > 0) {
                queryBuilder.append(" OFFSET ").append(offset);
            }
        }

        String query = queryBuilder.toString();
        String[] args = whereArgs.toArray(new String[0]);

        Log.d("DatabaseHelper", "查询: " + query);
        Log.d("DatabaseHelper", "参数: " + java.util.Arrays.toString(args));

        return db.rawQuery(query, args);
    }

    // 新增：获取数据总数（用于分页）
    public int getDataCount(String startDate, String endDate, String portName, String dataStatus) {
        SQLiteDatabase db = this.getReadableDatabase();

        List<String> whereClauses = new ArrayList<>();
        List<String> whereArgs = new ArrayList<>();

        // 日期条件
        if (startDate != null && !startDate.isEmpty()) {
            whereClauses.add(COLUMN_TIMESTAMP + " >= ?");
            whereArgs.add(startDate);
        }
        if (endDate != null && !endDate.isEmpty()) {
            whereClauses.add(COLUMN_TIMESTAMP + " <= ?");
            whereArgs.add(endDate);
        }

        // 端口名条件
        if (portName != null && !portName.isEmpty() && !portName.equals("全部")) {
            whereClauses.add(COLUMN_PORT_NAME + " = ?");
            whereArgs.add(portName);
        }

        // 数据状态条件
        if (dataStatus != null && !dataStatus.isEmpty() && !dataStatus.equals("全部")) {
            if (dataStatus.equals("发送")) {
                whereClauses.add(COLUMN_DATA + " LIKE ?");
                whereArgs.add("[发送]%");
            } else if (dataStatus.equals("接收")) {
                whereClauses.add(COLUMN_DATA + " LIKE ?");
                whereArgs.add("[接收]%");
            }
        }

        // 构建查询语句
        StringBuilder queryBuilder = new StringBuilder("SELECT COUNT(*) FROM " + TABLE_NAME);

        if (!whereClauses.isEmpty()) {
            queryBuilder.append(" WHERE ");
            for (int i = 0; i < whereClauses.size(); i++) {
                if (i > 0) {
                    queryBuilder.append(" AND ");
                }
                queryBuilder.append(whereClauses.get(i));
            }
        }

        String query = queryBuilder.toString();
        String[] args = whereArgs.toArray(new String[0]);

        Cursor cursor = db.rawQuery(query, args);
        int count = 0;
        if (cursor != null && cursor.moveToFirst()) {
            count = cursor.getInt(0);
        }
        if (cursor != null) {
            cursor.close();
        }

        return count;
    }

    public List<String> getAllPortNames() {
        List<String> portNames = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT DISTINCT " + COLUMN_PORT_NAME + " FROM " + TABLE_NAME, null);
        if (cursor != null) {
            while (cursor.moveToNext()) {
                portNames.add(cursor.getString(0)); // 获取第一列（端口名）
            }
            cursor.close(); // 关闭游标
        }
        db.close(); // 关闭数据库连接
        return portNames;
    }
    /**
     * 插入新的 Workflow
     */
    public long insertWorkflow(Workflow workflow) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COLUMN_WORKFLOW_NAME, workflow.getName());
        values.put(COLUMN_WORKFLOW_API_KEY, workflow.getApiKey());
        values.put(COLUMN_WORKFLOW_CREATED_TIME, System.currentTimeMillis());

        long id = db.insert(TABLE_WORKFLOW, null, values);
        db.close();
        return id;
    }
    /**
     * 获取所有 Workflow 的名称
     */
    @SuppressLint("Range")
    public List<String> getAllWorkflowNames() {
        List<String> workflowNames = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();

        // 使用 DISTINCT 确保名称不重复
        Cursor cursor = db.rawQuery("SELECT DISTINCT " + COLUMN_WORKFLOW_NAME +
                " FROM " + TABLE_WORKFLOW +
                " ORDER BY " + COLUMN_WORKFLOW_NAME + " ASC", null);

        if (cursor != null && cursor.moveToFirst()) {
            do {
                String name = cursor.getString(cursor.getColumnIndex(COLUMN_WORKFLOW_NAME));
                if (name != null && !name.trim().isEmpty()) {
                    workflowNames.add(name);
                }
            } while (cursor.moveToNext());
        }

        if (cursor != null) {
            cursor.close();
        }
        db.close();
        return workflowNames;
    }
    /**
     * 根据名称获取Workflow（获取第一个匹配的）
     */
    @SuppressLint("Range")
    public Workflow getWorkflowByName(String name) {
        SQLiteDatabase db = this.getReadableDatabase();
        Workflow workflow = null;

        Cursor cursor = db.query(TABLE_WORKFLOW,
                new String[]{COLUMN_WORKFLOW_ID, COLUMN_WORKFLOW_NAME,
                        COLUMN_WORKFLOW_API_KEY, COLUMN_WORKFLOW_CREATED_TIME},
                COLUMN_WORKFLOW_NAME + " = ?",
                new String[]{name},
                null, null,
                COLUMN_WORKFLOW_CREATED_TIME + " DESC LIMIT 1");

        if (cursor != null && cursor.moveToFirst()) {
            workflow = new Workflow();
            workflow.setId(cursor.getInt(cursor.getColumnIndex(COLUMN_WORKFLOW_ID)));
            workflow.setName(cursor.getString(cursor.getColumnIndex(COLUMN_WORKFLOW_NAME)));
            workflow.setApiKey(cursor.getString(cursor.getColumnIndex(COLUMN_WORKFLOW_API_KEY)));
            workflow.setCreatedTime(cursor.getLong(cursor.getColumnIndex(COLUMN_WORKFLOW_CREATED_TIME)));
        }

        if (cursor != null) {
            cursor.close();
        }
        db.close();

        return workflow;
    }
    /**
     * 删除 Workflow
     */
    public int deleteWorkflow(int id) {
        SQLiteDatabase db = this.getWritableDatabase();
        int result = db.delete(TABLE_WORKFLOW,
                COLUMN_WORKFLOW_ID + " = ?",
                new String[]{String.valueOf(id)});
        db.close();
        return result;
    }
    /**
     * 根据名称删除Workflow
     */
    public int deleteWorkflowByName(String name) {
        SQLiteDatabase db = this.getWritableDatabase();
        int result = db.delete(TABLE_WORKFLOW,
                COLUMN_WORKFLOW_NAME + " = ?",
                new String[]{name});
        db.close();
        return result;
    }
    // 添加或更新错误代码
    public long insertOrUpdateErrorCode(String errorCode, String meaning) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COLUMN_ERROR_CODE, errorCode);
        values.put(COLUMN_ERROR_MEANING, meaning);

        // 使用 REPLACE 策略，如果存在相同错误代码则更新
        long id = db.insertWithOnConflict(TABLE_ERROR_CODES, null, values, SQLiteDatabase.CONFLICT_REPLACE);
        db.close();
        return id;
    }

    // 根据错误代码查询含义
    public String getErrorMeaning(String errorCode) {
        String errorCodee = errorCode + "h";
        SQLiteDatabase db = this.getReadableDatabase();
        String meaning = null;

        Cursor cursor = db.query(TABLE_ERROR_CODES,
                new String[]{COLUMN_ERROR_MEANING},
                COLUMN_ERROR_CODE + " = ?",
                new String[]{errorCodee},
                null, null, null);

        if (cursor != null && cursor.moveToFirst()) {
            meaning = cursor.getString(0);
        }

        if (cursor != null) {
            cursor.close();
        }
        db.close();

        return meaning;
    }
    // 获取所有错误代码
    public List<String[]> getAllErrorCodes() {
        SQLiteDatabase db = this.getReadableDatabase();
        List<String[]> results = new ArrayList<>();

        Cursor cursor = db.query(TABLE_ERROR_CODES,
                new String[]{COLUMN_ERROR_CODE, COLUMN_ERROR_MEANING},
                null, null, null, null, COLUMN_ERROR_CODE);

        if (cursor != null && cursor.moveToFirst()) {
            do {
                @SuppressLint("Range") String code = cursor.getString(cursor.getColumnIndex(COLUMN_ERROR_CODE));
                @SuppressLint("Range") String meaning = cursor.getString(cursor.getColumnIndex(COLUMN_ERROR_MEANING));
                results.add(new String[]{code, meaning});
            } while (cursor.moveToNext());
        }

        if (cursor != null) {
            cursor.close();
        }
        db.close();

        return results;
    }
    // 清空错误代码表（用于重新导入）
    public void clearErrorCodes() {
        SQLiteDatabase db = this.getWritableDatabase();
        db.delete(TABLE_ERROR_CODES, null, null);
        db.close();
    }
    // 批量插入错误代码
    public void batchInsertErrorCodes(Map<String, String> errorCodeMap) {
        SQLiteDatabase db = this.getWritableDatabase();

        try {
            db.beginTransaction();

            for (Map.Entry<String, String> entry : errorCodeMap.entrySet()) {
                ContentValues values = new ContentValues();
                values.put(COLUMN_ERROR_CODE, entry.getKey());
                values.put(COLUMN_ERROR_MEANING, entry.getValue());

                db.insertWithOnConflict(TABLE_ERROR_CODES, null, values, SQLiteDatabase.CONFLICT_REPLACE);
            }

            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
            db.close();
        }
    }

}