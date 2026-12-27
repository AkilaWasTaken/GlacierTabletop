package dev.glacierlabs.glaciertabletop.runtime.storage;

import org.junit.jupiter.api.Test;

import java.sql.Driver;
import java.sql.DriverPropertyInfo;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertTrue;

class DriversTest {
    @Test
    void mysqlDriverWorksWithoutProtobuf() throws Exception {
        Driver driver = new com.mysql.cj.jdbc.Driver();
        String url = "jdbc:mysql://localhost:3306/glaciertabletop?useSSL=false&serverTimezone=UTC";
        assertTrue(driver.acceptsURL(url));
        DriverPropertyInfo[] info = driver.getPropertyInfo(url, new Properties());
        assertTrue(info.length > 0);
    }

    @Test
    void sqliteDriverLoads() throws Exception {
        Driver driver = new org.sqlite.JDBC();
        assertTrue(driver.acceptsURL("jdbc:sqlite:storage.db"));
    }
}
