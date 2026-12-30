package com.sarvarnadaf.devsecops.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import org.junit.jupiter.api.Test;

class PartSearchTest {

    @Test
    void theTitleIsAParameterNeverPartOfTheSql() throws Exception {
        Connection db = mock(Connection.class);
        PreparedStatement st = mock(PreparedStatement.class);
        ResultSet rs = mock(ResultSet.class);
        String attack = "x' OR '1'='1";
        when(db.prepareStatement("SELECT slug FROM parts WHERE title = ?")).thenReturn(st);
        when(st.executeQuery()).thenReturn(rs);
        when(rs.next()).thenReturn(true, false);
        when(rs.getString("slug")).thenReturn("sonarqube-quality-gate");

        assertThat(new PartSearch(db).byTitle(attack)).containsExactly("sonarqube-quality-gate");
        verify(st).setString(1, attack);
    }
}
