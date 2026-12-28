/*

    Copyright (C) 2026 Stanford HIVDB team

    Sierra is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    Sierra is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package edu.stanford.hivdb.graphql;

import static org.junit.Assert.*;

import java.io.FileNotFoundException;
import java.util.Collections;
import java.util.Map;

import org.junit.Test;

import graphql.ErrorType;
import graphql.ExceptionWhileDataFetching;
import graphql.GraphQLException;
import graphql.execution.ExecutionPath;
import graphql.language.SourceLocation;

public class GraphQLErrorFormatterTest {

	private static final String PREFIX = "Exception while fetching data (/field) : ";

	private static Map<String, Object> format(Throwable exc) {
		return GraphQLErrorFormatter.format(Collections.singletonList(
			new ExceptionWhileDataFetching(
				ExecutionPath.rootPath().segment("field"), exc, new SourceLocation(1, 2))
		)).get(0);
	}

	private static void assertHidden(Throwable exc) {
		Map<String, Object> error = format(exc);
		assertEquals(
			PREFIX + "Internal server error (error ID: " + error.get("errorId") + ")",
			error.get("message"));
	}

	@Test
	public void testUserMessageIsKept() {
		Map<String, Object> error = format(new GraphQLException("Too many sequences. (200 > 120)"));
		assertEquals(PREFIX + "Too many sequences. (200 > 120)", error.get("message"));
		assertEquals(ErrorType.DataFetchingException, error.get("type"));
		assertEquals(Collections.singletonList(new SourceLocation(1, 2)), error.get("locations"));
	}

	@Test
	public void testExceptionDetailsAreNotReturned() {
		assertFalse(format(new GraphQLException("message")).containsKey("details"));
	}

	@Test
	public void testUserMessageIsUnwrapped() {
		assertEquals(
			PREFIX + "Invalid input",
			format(new RuntimeException(new IllegalArgumentException("Invalid input"))).get("message"));
	}

	@Test
	public void testRuntimeMessagesAreHidden() {
		assertHidden(new RuntimeException((String) null));
		assertHidden(new RuntimeException("No enum constant com.example.Color.RED"));
		assertHidden(new RuntimeException(new FileNotFoundException("/srv/data.xml (No such file or directory)")));
		assertHidden(new NullPointerException("Cannot invoke \"String.length()\" because \"<local1>\" is null"));
		assertHidden(new ClassCastException("class A cannot be cast to class B"));
	}

}
