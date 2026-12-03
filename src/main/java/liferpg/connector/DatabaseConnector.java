package liferpg.connector;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * DB 연결 정보를 관리하고 Connection을 제공한다.
 *
 * 접속 정보(user, password, url)는 파일에 저장하지 않고,
 * 앱 시작 시 연결 창에서 입력받은 값을 메모리의 Properties에 주입해서 사용한다.
 * (앱을 끄면 사라지므로 비밀번호가 파일로 남지 않음)
 */
public class DatabaseConnector {

	// 기본 접속 주소 (db.properties가 없을 때 사용)
	private static final String DEFAULT_URL = "jdbc:mariadb://localhost:3306/life_rpg";
	private static final String DEFAULT_USER = "root";

	// 연결 창에서 입력받은 접속 정보 (메모리에만 보관)
	private static final Properties props = new Properties();

	public DatabaseConnector() {}

	/**
	 * 입력받은 계정으로 DB 서버 연결을 시험하고, 성공하면 접속 정보를 Properties에 주입한다.
	 * DB(life_rpg)가 아직 없어도 서버에만 접속되면 성공 (DB는 SchemaInitializer가 만든다).
	 * @return 연결 성공 여부
	 */
	public static boolean configure(String user, String password, String url) {
		try (Connection conn = DriverManager.getConnection(toServerUrl(url), user, password)) {
			props.setProperty("user", user);
			props.setProperty("password", password);
			props.setProperty("url", url);
			return true;
		} catch (SQLException e) {
			System.out.println("DB 연결 실패: " + e.getMessage());
			return false;
		}
	}

	/** 연결 창에 미리 채워 둘 기본값 (개발용 db.properties가 있으면 그 값, 없으면 기본값) */
	public static Properties loadDefaults() {
		Properties defaults = new Properties();
		defaults.setProperty("user", DEFAULT_USER);
		defaults.setProperty("password", "");
		defaults.setProperty("url", DEFAULT_URL);

		try (InputStream is = DatabaseConnector.class.getClassLoader()
				.getResourceAsStream("db/db.properties")) {
			if (is != null) {
				defaults.load(is);
			}
		} catch (IOException e) {
			// 파일이 없거나 읽기 실패해도 기본값으로 진행
		}
		return defaults;
	}

	/** DAO들이 사용하는 Connection (configure에서 주입된 정보로 life_rpg DB에 연결) */
	public static Connection getConnection() throws FileNotFoundException, IOException {
		checkConfigured();
		try {
			return DriverManager.getConnection(
					props.getProperty("url"),
					props.getProperty("user"),
					props.getProperty("password"));
		} catch (SQLException e) {
			e.printStackTrace();
			System.out.println("DB 연결 정보를 확인하세요");
			return null;
		}
	}

	/** DB를 지정하지 않고 서버에만 연결 (DB/테이블 생성용, SchemaInitializer가 사용) */
	static Connection getServerConnection() throws SQLException {
		checkConfigured();
		return DriverManager.getConnection(
				toServerUrl(props.getProperty("url")),
				props.getProperty("user"),
				props.getProperty("password"));
	}

	/** url의 DB 이름 (jdbc:mariadb://localhost:3306/life_rpg -> life_rpg) */
	static String getDatabaseName() {
		checkConfigured();
		String url = props.getProperty("url");
		String rest = url.substring(url.indexOf("//") + 2);   // localhost:3306/life_rpg?...
		int slash = rest.indexOf('/');
		if (slash < 0) {
			return "";
		}
		String name = rest.substring(slash + 1);
		int q = name.indexOf('?');
		return q < 0 ? name : name.substring(0, q);
	}

	// jdbc:mariadb://localhost:3306/life_rpg -> jdbc:mariadb://localhost:3306/
	private static String toServerUrl(String url) {
		int start = url.indexOf("//") + 2;
		int slash = url.indexOf('/', start);
		return slash < 0 ? url + "/" : url.substring(0, slash + 1);
	}

	private static void checkConfigured() {
		if (props.isEmpty()) {
			throw new IllegalStateException("DB 접속 정보가 없습니다. 먼저 configure()를 호출하세요.");
		}
	}
}
