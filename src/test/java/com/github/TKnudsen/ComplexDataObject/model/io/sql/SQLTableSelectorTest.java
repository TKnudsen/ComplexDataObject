package com.github.TKnudsen.ComplexDataObject.model.io.sql;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.fail;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * <p>
 * Verifies incremental SELECT resource lifetime and transaction cleanup without
 * requiring a database connection.
 * </p>
 *
 * @version 1.00
 * @since 2026
 */
public class SQLTableSelectorTest {

	@Test
	public void closesResultBeforeCommitAndRestoresAutocommit() throws Exception {
		JdbcFixture jdbc = new JdbcFixture();
		SQLTableSelector.selectQuery(jdbc.connection, "SELECT value FROM items", 50, result -> {
			assertSame(jdbc.result, result);
			jdbc.events.add("consume");
		});
		assertEquals(List.of("autocommit:false", "fetch:50", "execute", "consume", "result.close",
				"commit", "statement.close", "autocommit:true"), jdbc.events);
	}

	@Test
	public void rollsBackAndPreservesSqlCallbackFailure() throws Exception {
		JdbcFixture jdbc = new JdbcFixture();
		SQLException failure = new SQLException("callback failed");
		try {
			SQLTableSelector.selectQuery(jdbc.connection, "SELECT value FROM items", 50, result -> {
				throw failure;
			});
			fail("Expected callback failure");
		} catch (SQLException actual) {
			assertSame(failure, actual);
		}
		assertFailureCleanup(jdbc);
	}

	@Test
	@SuppressWarnings("deprecation")
	public void compatibilityWrapperRollsBackRuntimeCallbackFailure() throws Exception {
		JdbcFixture jdbc = new JdbcFixture();
		IllegalStateException failure = new IllegalStateException("callback failed");
		try {
			SQLTableSelector.streamQuery(jdbc.connection, "SELECT value FROM items", 50, result -> {
				throw failure;
			});
			fail("Expected callback failure");
		} catch (IllegalStateException actual) {
			assertSame(failure, actual);
		}
		assertFailureCleanup(jdbc);
	}

	private static void assertFailureCleanup(JdbcFixture jdbc) {
		assertEquals(List.of("autocommit:false", "fetch:50", "execute", "result.close", "statement.close",
				"rollback", "autocommit:true"), jdbc.events);
	}

	private static final class JdbcFixture {
		private final List<String> events = new ArrayList<>();
		private final ResultSet result = proxy(ResultSet.class, (method, args) -> {
			if (method.equals("close")) {
				events.add("result.close");
				return null;
			}
			throw new AssertionError("Unexpected result-set call: " + method);
		});
		private final Statement statement = proxy(Statement.class, (method, args) -> {
			switch (method) {
				case "setFetchSize" :
					events.add("fetch:" + args[0]);
					return null;
				case "executeQuery" :
					events.add("execute");
					return result;
				case "close" :
					events.add("statement.close");
					return null;
				default :
					throw new AssertionError("Unexpected statement call: " + method);
			}
		});
		private final Connection connection = proxy(Connection.class, (method, args) -> {
			switch (method) {
				case "getAutoCommit" :
					return true;
				case "setAutoCommit" :
					events.add("autocommit:" + args[0]);
					return null;
				case "createStatement" :
					return statement;
				case "commit" :
					events.add("commit");
					return null;
				case "rollback" :
					events.add("rollback");
					return null;
				default :
					throw new AssertionError("Unexpected connection call: " + method);
			}
		});
	}

	@FunctionalInterface
	private interface JdbcCall {
		Object invoke(String method, Object[] args);
	}

	private static <T> T proxy(Class<T> type, JdbcCall call) {
		return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
				(instance, method, args) -> call.invoke(method.getName(), args)));
	}
}
