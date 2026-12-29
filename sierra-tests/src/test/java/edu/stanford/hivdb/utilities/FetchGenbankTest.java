package edu.stanford.hivdb.utilities;

import static org.junit.Assert.assertEquals;

import java.util.List;

import org.junit.Test;

/** The other tests of FastaUtils are in sierra-core; this one needs the network */
public class FetchGenbankTest {

	@Test
	public void test() {
		assertEquals(2, FastaUtils.fetchGenbank(List.of("AF096883", "Z48731")).size());
	}

}
