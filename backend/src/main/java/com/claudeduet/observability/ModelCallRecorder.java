package com.claudeduet.observability;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelCallListener.ModelCall;
import com.claudeduet.llm.ModelClient.Reply;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.persistence.Span;
import com.claudeduet.persistence.SpanRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Records each model call of a run, without prompt, request, email or answer text. */
@Component
public class ModelCallRecorder {

	static final String TYPE = "MODEL_CALL";

	private final SpanRepository spans;

	private final RunRepository runs;

	private final TransactionTemplate transaction;

	public ModelCallRecorder(SpanRepository spans, RunRepository runs, TransactionTemplate transaction) {
		this.spans = spans;
		this.runs = runs;
		this.transaction = transaction;
	}

	public ModelCallListener forRun(UUID runId) {
		return call -> transaction.executeWithoutResult(status -> record(runId, call));
	}

	private void record(UUID runId, ModelCall call) {
		Reply reply = call.reply();
		Map<String, Object> details = new LinkedHashMap<>();
		details.put("prompt_version", call.prompt().version());
		details.put("prompt_sha256", call.prompt().sha256());
		details.put("model", call.model());
		details.put("try", call.number());
		if (call.step() != null) {
			details.put("step", call.step());
		}
		if (reply != null) {
			details.put("input_tokens", reply.inputTokens());
			details.put("output_tokens", reply.outputTokens());
			details.put("stop_reason", reply.stopReason().name());
			if (reply.costUsd() != null) {
				details.put("cost_usd", reply.costUsd());
			}
		}
		spans.save(new Span(runId, TYPE, call.prompt().name(), details, null, call.status().name(), call.errorCode(),
				call.durationMs()));
		int tokens = (reply != null) ? reply.inputTokens() + reply.outputTokens() : 0;
		BigDecimal cost = (reply != null) ? reply.costUsd() : null;
		runs.addModelCall(runId, tokens, cost);
	}

}
