package com.athilaf.flagplatform.api;

import com.athilaf.flagplatform.flags.FlagDefinition;
import com.athilaf.flagplatform.flags.FlagEvaluator;
import com.athilaf.flagplatform.flags.FlagRepository;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/flags")
public class FlagController {

    private final FlagRepository repository;
    private final FlagEvaluator evaluator;

    public FlagController(FlagRepository repository, FlagEvaluator evaluator) {
        this.repository = repository;
        this.evaluator = evaluator;
    }

    @GetMapping
    public Map<String, FlagDefinition> listAll() {
        return repository.findAll();
    }

    @PutMapping("/{flagKey}")
    public FlagDefinition upsert(@PathVariable String flagKey, @RequestBody FlagUpsertRequest request) {
        var definition = new FlagDefinition(
                flagKey, request.enabled(), request.rolloutPercentage(), request.tenantOverrides());
        repository.upsert(definition);
        return definition;
    }

    @GetMapping("/{flagKey}/evaluate")
    public EvaluationResponse evaluate(
            @PathVariable String flagKey,
            @RequestParam String userId,
            @RequestHeader(value = "X-Tenant-Id", required = false, defaultValue = "default") String tenantId) {
        boolean enabled = evaluator.evaluate(flagKey, tenantId, userId);
        return new EvaluationResponse(flagKey, enabled);
    }
}
