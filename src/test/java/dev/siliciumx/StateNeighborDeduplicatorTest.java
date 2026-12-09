package dev.siliciumx;

import dev.siliciumx.memory.StateNeighborDeduplicator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

class StateNeighborDeduplicatorTest {
	@Test
	void deduplicatesIdenticalNeighborRowsAndPreservesDistinctRows() {
		String a = new String("stateA");
		String b = new String("stateB");
		String c = new String("stateC");

		String[] row1 = new String[] {a, b};
		String[] row2 = new String[] {a, b};
		String[] row3 = new String[] {a, c};

		String[] canon1 = StateNeighborDeduplicator.deduplicateNeighborRow(row1);
		String[] canon2 = StateNeighborDeduplicator.deduplicateNeighborRow(row2);
		String[] canon3 = StateNeighborDeduplicator.deduplicateNeighborRow(row3);

		assertSame(canon1, canon2);
		assertNotSame(canon1, canon3);
		assertSame(String[].class, canon2.getClass());
	}
}
