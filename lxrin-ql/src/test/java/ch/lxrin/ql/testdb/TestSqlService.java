package ch.lxrin.ql.testdb;

import org.eclipse.scout.rt.server.jdbc.postgresql.AbstractPostgreSqlService;

/** The application's SQL service, configured from system properties set by the test. */
public class TestSqlService extends AbstractPostgreSqlService {

    @Override
    protected String getConfiguredJdbcMappingName() {
        return System.getProperty("test.jdbc.url");
    }

    @Override
    protected String getConfiguredUsername() {
        return System.getProperty("test.jdbc.user");
    }

    @Override
    protected String getConfiguredPassword() {
        return System.getProperty("test.jdbc.password");
    }
}
