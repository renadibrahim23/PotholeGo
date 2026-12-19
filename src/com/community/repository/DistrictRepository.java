package com.community.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Repository;

import com.community.database.DatabaseConnection;
import com.community.model.lookup.District;

@Repository
public class DistrictRepository {
    private final DatabaseConnection db = DatabaseConnection.getInstance();

    public DistrictRepository() {
        synchronized (db) {
            if (findAll().isEmpty()) {
                try {
                    db.execute("INSERT INTO districts (name) VALUES (?)", "Nasr City");
                    db.execute("INSERT INTO districts (name) VALUES (?)", "Maadi");
                    db.execute("INSERT INTO districts (name) VALUES (?)", "Heliopolis");
                } catch (SQLException e) {
                    throw new IllegalStateException("Could not seed districts", e);
                }
            }
        }
    }

    public List<District> findAll() {
        synchronized (db) {
            try (ResultSet rs = db.query("SELECT id, name FROM districts ORDER BY name")) {
                List<District> districts = new ArrayList<>();
                while (rs.next()) {
                    districts.add(new District(rs.getInt("id"), rs.getString("name")));
                }
                return districts;
            } catch (SQLException e) {
                throw new IllegalStateException("Could not load districts", e);
            }
        }
    }

    public boolean existsById(int id) {
        synchronized (db) {
            try (ResultSet rs = db.query("SELECT 1 FROM districts WHERE id = ?", id)) {
                return rs.next();
            } catch (SQLException e) {
                throw new IllegalStateException("Could not check district", e);
            }
        }
    }
}
