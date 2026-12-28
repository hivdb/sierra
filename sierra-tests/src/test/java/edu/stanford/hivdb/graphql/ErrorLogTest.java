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

import org.junit.Test;

public class ErrorLogTest {

	@Test
	public void testToJsonIsOneLineWithCauses() {
		ErrorLog errorLog = new ErrorLog();
		String json = errorLog.toJson(
			new RuntimeException("first\nsecond", new IllegalStateException("root cause")));
		assertFalse(json.contains("\n"));
		assertTrue(json.contains(errorLog.getErrorId()));
		assertTrue(json.contains("java.lang.IllegalStateException"));
		assertTrue(json.contains("root cause"));
		assertTrue(json.contains("ErrorLogTest.testToJsonIsOneLineWithCauses"));
	}

	@Test
	public void testLongMessageIsTruncated() {
		String json = new ErrorLog().toJson(new RuntimeException("A".repeat(100000)));
		assertTrue(json.length() < 10000);
	}

}
