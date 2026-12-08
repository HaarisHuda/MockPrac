import java.math.BigDecimal;
import java.sql.*;
import java.util.*;

/** A disposable, in-memory exam schema. Only the fixture loader can write to it. */
final class HsqlFixture implements AutoCloseable {
    private final Connection admin, reader;
    private final List<Object> tables;

    HsqlFixture(List<Object> ddl, List<Object> tables) throws SQLException {
        this.tables = tables;
        String url = "jdbc:hsqldb:mem:" + UUID.randomUUID() + ";shutdown=true";
        admin = DriverManager.getConnection(url, "SA", UUID.randomUUID().toString());
        String password = UUID.randomUUID().toString();
        try (Statement setup = admin.createStatement()) {
            setup.execute("CREATE USER PRACTICE PASSWORD '" + password + "'");
            for (Object sql : ddl) setup.execute(sql.toString());
            for (Object table : tables) setup.execute("GRANT SELECT ON " + table + " TO PRACTICE");
        }
        reader = DriverManager.getConnection(url, "PRACTICE", password);
        reader.setReadOnly(true);
        admin.setAutoCommit(false);
    }

    void load(List<Object> fixture) throws SQLException {
        try (Statement clear = admin.createStatement()) {
            for (int i=tables.size()-1; i>=0; i--) clear.executeUpdate("DELETE FROM " + tables.get(i));
        }
        for (int i=0; i<tables.size(); i++) {
            var rows = PracticeServer.arr(fixture.get(i));
            if (rows.isEmpty()) continue;
            int count = PracticeServer.arr(rows.get(0)).size();
            String parameters = String.join(",", Collections.nCopies(count, "?"));
            try (var insert = admin.prepareStatement("INSERT INTO " + tables.get(i) + " VALUES (" + parameters + ")")) {
                for (Object row : rows) {
                    var cells = PracticeServer.arr(row);
                    for (int j=0; j<count; j++) insert.setObject(j+1, cells.get(j));
                    insert.addBatch();
                }
                insert.executeBatch();
            }
        }
        admin.commit();
    }

    record Table(List<String> columns, List<List<Object>> rows, boolean truncated) {}
    Table select(String sql, int limit) throws SQLException {
        try (var query = reader.prepareStatement(sql)) {
            if (query.getMetaData()==null) throw new SQLException("Expected a result table");
            query.setMaxRows(limit+1);
            try (var result = query.executeQuery()) {
                var columns = new ArrayList<String>();
                for (int i=1;i<=result.getMetaData().getColumnCount();i++) columns.add(result.getMetaData().getColumnLabel(i));
                var rows = new ArrayList<List<Object>>();
                while(result.next()) {
                    if(rows.size()==limit) return new Table(columns,rows,true);
                    var row = new ArrayList<Object>();
                    for (int i=1;i<=columns.size();i++) {
                        Object value = result.getObject(i);
                        if(value instanceof byte[] bytes) value = HexFormat.of().formatHex(bytes);
                        else if(value instanceof Number n) {
                            try { value=new BigDecimal(n.toString()).stripTrailingZeros(); }
                            catch(NumberFormatException e){ value=n.toString(); }
                        } else if(value!=null && !(value instanceof Boolean)) value=result.getString(i);
                        if(value instanceof String s && result.getMetaData().getColumnType(i)==Types.CHAR) value=s.replaceFirst(" +$","");
                        row.add(value);
                    }
                    rows.add(row);
                }
                return new Table(columns,rows,false);
            }
        }
    }
    public void close() throws SQLException {
        try {reader.close();} finally {admin.close();}
    }
}
