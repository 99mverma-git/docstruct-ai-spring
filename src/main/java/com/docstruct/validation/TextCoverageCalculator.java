package com.docstruct.validation;

import com.docstruct.common.TextUtils;
import com.docstruct.export.ComponentView;
import com.docstruct.export.SectionView;
import com.docstruct.export.StructuredDocumentView;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * The "no text lost" check: what share of the words in the source document also appear in the
 * structured output?
 *
 * <p>Both texts are split into words (lower case, letters and digits only). Each source word is
 * counted as covered if the output still has an unused copy of it, so repeated words are
 * counted correctly. 1.0 means every word made it into the output; a low value means the
 * pipeline dropped content and the document should be reviewed.
 */
@Component
public class TextCoverageCalculator {

    public double coverage(String sourceText, StructuredDocumentView output) {
        String[] sourceWords = words(sourceText);
        if (sourceWords.length == 0) {
            return 1.0;
        }
        Map<String, Integer> available = new HashMap<>();
        for (String word : words(outputText(output))) {
            available.merge(word, 1, Integer::sum);
        }
        int covered = 0;
        for (String word : sourceWords) {
            Integer left = available.get(word);
            if (left != null && left > 0) {
                covered++;
                available.put(word, left - 1);
            }
        }
        return Math.round((double) covered / sourceWords.length * 1000) / 1000.0;
    }

    private static String outputText(StructuredDocumentView output) {
        StringBuilder text = new StringBuilder();
        if (output.title() != null) {
            text.append(output.title()).append(' ');
        }
        for (SectionView section : output.sections()) {
            if (section.heading() != null) {
                text.append(section.heading()).append(' ');
            }
            for (ComponentView component : section.components()) {
                text.append(component.content()).append(' ');
            }
        }
        return text.toString();
    }

    private static String[] words(String text) {
        String normalized = TextUtils.normalize(text);
        return normalized.isEmpty() ? new String[0] : normalized.split(" ");
    }
}
