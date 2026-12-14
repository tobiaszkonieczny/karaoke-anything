package com.karaokeanything.backend.processing;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** Polls the queue in the background. Turned off in tests, which call the worker directly. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.processing.enabled", havingValue = "true")
public class ProcessingScheduler {

	private final ProcessingWorker worker;

	public ProcessingScheduler(ProcessingWorker worker) {
		this.worker = worker;
	}

	// The default scheduler has a single thread, so tracks are processed strictly one at a time
	@Scheduled(fixedDelayString = "${app.processing.poll-interval}")
	public void poll() {
		worker.processQueue();
	}
}
