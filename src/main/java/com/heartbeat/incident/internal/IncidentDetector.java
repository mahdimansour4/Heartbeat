package com.heartbeat.incident.internal;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.heartbeat.checker.api.CheckCompleted;
import com.heartbeat.incident.api.IncidentOpened;
import com.heartbeat.incident.api.IncidentResolved;
import com.heartbeat.incident.internal.QuorumEvaluator.Verdict;
import com.heartbeat.monitor.api.MonitorDeleted;
import com.heartbeat.monitor.api.MonitorDirectory;
import com.heartbeat.monitor.api.MonitorInfo;
import com.heartbeat.monitor.api.MonitorReconfigured;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Turns check results into incidents. Results may arrive late, twice or all at once, so every entry point first takes the
 * monitor's lock and then works on committed state.
 */
@Service
public class IncidentDetector {

	private final RegionStates states;

	private final IncidentRepository incidents;

	private final IncidentEventRepository timeline;

	private final MonitorDirectory monitors;

	private final QuorumEvaluator quorum;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	IncidentDetector(RegionStates states, IncidentRepository incidents, IncidentEventRepository timeline,
			MonitorDirectory monitors, IncidentProperties properties, ApplicationEventPublisher events, Clock clock) {
		this.states = states;
		this.incidents = incidents;
		this.timeline = timeline;
		this.monitors = monitors;
		this.quorum = new QuorumEvaluator(properties.quorum());
		this.events = events;
		this.clock = clock;
	}

	@Transactional
	public void process(CheckCompleted result) {
		states.lock(result.monitorId());
		Optional<MonitorInfo> monitor = monitors.find(result.monitorId())
			.filter(info -> appliesTo(info, result));
		if (monitor.isEmpty() || !states.record(result)) {
			return;
		}
		List<RegionState> round = states.inRound(result.monitorId(), result.scheduledAt());
		Verdict verdict = quorum.evaluate(round);
		Optional<Incident> open = incidents.findByMonitorIdAndResolvedAtIsNull(result.monitorId());
		if (open.isPresent()) {
			noteRegionChange(open.get(), result);
			if (verdict == Verdict.UP) {
				resolve(open.get(), result.scheduledAt(), "Up again in " + healthyRegions(round));
			}
		}
		else if (verdict == Verdict.DOWN) {
			open(monitor.get(), result.scheduledAt(), round);
		}
	}

	private static boolean appliesTo(MonitorInfo monitor, CheckCompleted result) {
		return monitor.enabled() && !result.scheduledAt().isBefore(monitor.settingsChangedAt());
	}

	/** Runs inside the change itself, so a paused monitor is never left with an open incident. */
	@EventListener
	@Transactional(propagation = Propagation.MANDATORY)
	public void on(MonitorReconfigured event) {
		states.lock(event.monitorId());
		states.forget(event.monitorId());
		incidents.findByMonitorIdAndResolvedAtIsNull(event.monitorId())
			.ifPresent(incident -> resolve(incident, clock.instant(),
					event.enabled() ? "Monitor settings were changed" : "Monitor was paused"));
	}

	/**
	 * Foreign keys remove everything about the monitor. Taking the lock first keeps the order of locks the same as in
	 * {@link #process}, because the opposite order could deadlock the two.
	 */
	@EventListener
	@Transactional(propagation = Propagation.MANDATORY)
	public void on(MonitorDeleted event) {
		states.lock(event.monitorId());
	}

	private void open(MonitorInfo monitor, Instant at, List<RegionState> round) {
		List<RegionState> failing = round.stream().filter(state -> !state.success()).toList();
		String cause = Optional.ofNullable(failing.getFirst().error()).orElse("Check failed");
		Incident incident = incidents.save(new Incident(monitor.orgId(), monitor.id(), at, cause));
		timeline.save(IncidentEvent.opened(incident));
		failing.forEach(state -> timeline.save(IncidentEvent.regionChanged(incident, state, at)));
		events.publishEvent(new IncidentOpened(incident.getId(), monitor.orgId(), monitor.id(), at, cause));
	}

	/** Compares with the region's last entry in this incident, so the timeline shows changes rather than every check. */
	private void noteRegionChange(Incident incident, CheckCompleted result) {
		boolean wasDown = timeline
			.findFirstByIncidentIdAndRegionOrderByOccurredAtDescIdDesc(incident.getId(), result.region())
			.filter(event -> event.getType() == IncidentEvent.Type.REGION_DOWN)
			.isPresent();
		if (wasDown == result.success()) {
			RegionState state = new RegionState(result.region(), result.success(), result.error());
			timeline.save(IncidentEvent.regionChanged(incident, state, result.scheduledAt()));
		}
	}

	private void resolve(Incident incident, Instant at, String reason) {
		incident.resolve(at);
		timeline.save(IncidentEvent.resolved(incident, reason, at));
		events.publishEvent(new IncidentResolved(incident.getId(), incident.getOrgId(), incident.getMonitorId(), at,
				reason));
	}

	private static String healthyRegions(List<RegionState> round) {
		return String.join(", ", round.stream().filter(RegionState::success).map(RegionState::region).toList());
	}

}
