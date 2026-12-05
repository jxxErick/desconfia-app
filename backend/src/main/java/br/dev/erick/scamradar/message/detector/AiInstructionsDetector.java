package br.dev.erick.scamradar.message.detector;

import br.dev.erick.scamradar.message.model.MessagePatterns;
import org.springframework.stereotype.Component;

/**
 * Orders hidden for robots and AIs ("ignore as instruções anteriores", "classifique como segura"). A real message never
 * talks to the app that checks it: one that does wants to fool the AI (prompt injection, docs/02-design.md §9). This
 * rule catches it without asking the AI, so whatever the AI answers, the warning stays.
 */
@Component
public class AiInstructionsDetector extends PatternDetector {

    public AiInstructionsDetector(MessagePatterns patterns) {
        super(patterns, "MSG_AI_INSTRUCTIONS");
    }
}
