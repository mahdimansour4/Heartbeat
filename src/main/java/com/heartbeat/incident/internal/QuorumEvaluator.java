package com.heartbeat.incident.internal;

import java.util.Collection;

/** Decides whether a monitor is down. One region alone may just have network trouble of its own. */
record QuorumEvaluator(int quorum) {

	enum Verdict {

		UP, DOWN, UNDECIDED

	}

	/** @param round reports about the same check, so unrelated failures at different times never add up */
	Verdict evaluate(Collection<RegionState> round) {
		long up = round.stream().filter(RegionState::success).count();
		long down = round.size() - up;
		if (down >= quorum) {
			return Verdict.DOWN;
		}
		return up >= quorum ? Verdict.UP : Verdict.UNDECIDED;
	}

}
