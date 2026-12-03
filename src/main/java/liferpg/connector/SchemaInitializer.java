package liferpg.connector;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * 앱 시작 시 DB와 테이블이 있는지 확인하고, 없으면 schema.sql을 실행해 만든다.
 * (사용자가 HeidiSQL로 schema.sql을 직접 실행하지 않아도 되게 하기 위함)
 */
public class SchemaInitializer {

	private static final String SCHEMA_FILE = "db/schema.sql";
	private static final String[] REQUIRED_TABLES = { "user", "questset", "quest" };

	/** 처음 실행이라 테이블을 새로 만들었는지 / 이미 있었는지 */
	public enum Result { CREATED, ALREADY_EXISTS }

	private SchemaInitializer() {}

	/**
	 * 필요한 테이블이 모두 있으면 아무것도 하지 않고, 하나도 없으면 schema.sql을 실행한다.
	 * 일부만 있으면(구조가 깨진 상태) 덮어쓰지 않고 예외를 던진다.
	 */
	public static Result initializeIfNeeded() throws SQLException, IOException {
		String dbName = DatabaseConnector.getDatabaseName();

		try (Connection conn = DatabaseConnector.getServerConnection()) {
			int existing = countExistingTables(conn, dbName);

			if (existing == REQUIRED_TABLES.length) {
				return Result.ALREADY_EXISTS;
			}
			if (existing > 0) {
				throw new SQLException("DB '" + dbName + "'에 테이블이 일부만 있습니다 (" + existing + "/"
						+ REQUIRED_TABLES.length + "). HeidiSQL에서 DB를 지우고 다시 실행하세요.");
			}

			runSchema(conn);
			return Result.CREATED;
		}
	}

	// information_schema에서 필요한 테이블이 몇 개 있는지 센다
	private static int countExistingTables(Connection conn, String dbName) throws SQLException {
		String sql = "SELECT COUNT(*) FROM information_schema.tables "
				+ "WHERE table_schema = ? AND table_name IN (?, ?, ?)";
		try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
			pstmt.setString(1, dbName);
			for (int i = 0; i < REQUIRED_TABLES.length; i++) {
				pstmt.setString(i + 2, REQUIRED_TABLES[i]);
			}
			try (ResultSet rs = pstmt.executeQuery()) {
				rs.next();
				return rs.getInt(1);
			}
		}
	}

	// schema.sql을 문장(;) 단위로 나눠서 차례로 실행한다
	private static void runSchema(Connection conn) throws SQLException, IOException {
		try (Statement stmt = conn.createStatement()) {
			for (String sql : readStatements()) {
				stmt.execute(sql);
			}
		}
	}

	// classpath(jar 안)의 schema.sql을 읽어 문장 목록으로 만든다
	private static List<String> readStatements() throws IOException {
		InputStream is = SchemaInitializer.class.getClassLoader().getResourceAsStream(SCHEMA_FILE);
		if (is == null) {
			throw new FileNotFoundException("classpath에서 " + SCHEMA_FILE + "을 찾을 수 없습니다.");
		}

		StringBuilder sb = new StringBuilder();
		try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
			String line;
			while ((line = reader.readLine()) != null) {
				String trimmed = line.trim();
				if (trimmed.startsWith("--") || trimmed.startsWith("#")) {
					continue; // 주석 줄은 건너뜀
				}
				sb.append(line).append('\n');
			}
		}

		List<String> statements = new ArrayList<>();
		for (String part : sb.toString().split(";")) {
			if (!part.isBlank()) {
				statements.add(part.trim());
			}
		}
		return statements;
	}
}
