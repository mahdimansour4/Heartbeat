package com.heartbeat.incident.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import com.heartbeat.incident.internal.QuorumEvaluator.Verdict;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class QuorumEvaluatorTest {

	@ParameterizedTest(name = "quorum {0}: {1} up, {2} down -> {3}")
	@CsvSource({
			// two of three
			"2, 3, 0, UP", "2, 2, 1, UP", "2, 1, 2, DOWN", "2, 0, 3, DOWN",
			// still waiting for reports, or only one checker is alive
			"2, 0, 0, UNDECIDED", "2, 1, 0, UNDECIDED", "2, 0, 1, UNDECIDED", "2, 1, 1, UNDECIDED",
			// a single local region
			"1, 1, 0, UP", "1, 0, 1, DOWN" })
	void evaluate_reports_followTheQuorum(int quorum, int up, int down, Verdict expected) {
		assertThat(new QuorumEvaluator(quorum).evaluate(round(up, down))).isEqualTo(expected);
	}

	private static List<RegionState> round(int up, int down) {
		return Stream.concat(IntStream.range(0, up).mapToObj(i -> new RegionState("up-" + i, true, null)),
				IntStream.range(0, down).mapToObj(i -> new RegionState("down-" + i, false, "Connection failed")))
			.toList();
	}

}
