package com.sarvarnadaf.devsecops.practice;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Practice code for part 7: find course parts by title. Nothing in the app calls it. */
public class PartSearch {

    private final Connection db;

    public PartSearch(Connection db) {
        this.db = db;
    }

    public List<String> byTitle(String title) throws SQLException {
        List<String> found = new ArrayList<>();
        try (PreparedStatement st = db.prepareStatement("SELECT slug FROM parts WHERE title = ?")) {
            st.setString(1, title);
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) {
                    found.add(rs.getString("slug"));
                }
            }
        }
        return found;
    }
}
