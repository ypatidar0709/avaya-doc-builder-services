package com.avaya.eproject.iso.sow.ipt.handler;

import com.avaya.eproject.iso.sow.ipt.model.IptNode;
import com.avaya.eproject.iso.sow.lifecycle.InterviewContext;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Fallback handler for any SubCategory that has no offer-specific {@link SubCategoryHandler}.
 *
 * <p>Ports the legacy {@code genBasicHandler}/{@code processQuestions} behaviour: walk every
 * {@code Question} under the SubCategory and write {@code Sequence → Response} into the interview
 * data namespace. The legacy additionally remaps each {@code Sequence} to a DB-resolved accessor
 * via {@code getQuestionMapping}/{@code ASDQuestionAnswerFuzzySelect}; that mapping is a separate
 * porting seam, so here we store under the raw {@code Sequence} key (which is itself the accessor
 * for the {@code GQ_*}/{@code Q_*} global/offer questions).
 *
 * <p>This bean is the registry's designated fallback and is intentionally excluded from the
 * name-indexed handler map (see {@link SubCategoryHandlerRegistry}).
 */
@Component
public class GenericOfferHandler implements SubCategoryHandler {

    private final QuestionAccessorMapper accessorMapper;

    public GenericOfferHandler(QuestionAccessorMapper accessorMapper) {
        this.accessorMapper = accessorMapper;
    }

    /** Sentinel — not a real IPT SubCategory name; the registry uses this instance as the fallback. */
    @Override
    public String iptName() {
        return "(generic)";
    }

    @Override
    public void handle(IptNode subCategory, InterviewContext ctx) {
        Long offerId = accessorMapper.offerIdForName(subCategory.attr("Name"));
        Map<String, String> accessorByQuestion = accessorMapper.accessorsForOffer(offerId);

        for (IptNode question : descendantQuestions(subCategory)) {
            String sequence = question.attr("Sequence");
            if (sequence == null || sequence.isBlank()) {
                continue;
            }
            String value = question.attr("Response");
            value = value == null ? "" : value.trim();
            String seq = sequence.trim();

            // Store under the raw sequence (self-named accessors) ...
            ctx.putData(seq, value);
            // ... and under the mapped interview accessor the content criteria reference (e.g. data.channel).
            String accessor = accessorByQuestion.get(seq.toUpperCase());
            if (accessor != null && !accessor.isBlank()) {
                ctx.put("dc.configuration.interview." + accessor, value);
            }
        }
    }

    /** Questions live under {@code SubCategory > SectionHeader > Question}, so collect recursively. */
    private static List<IptNode> descendantQuestions(IptNode node) {
        List<IptNode> out = new ArrayList<>();
        collectQuestions(node, out);
        return out;
    }

    private static void collectQuestions(IptNode node, List<IptNode> out) {
        for (IptNode child : node.children()) {
            if ("Question".equals(child.name())) {
                out.add(child);
            }
            collectQuestions(child, out);
        }
    }
}
