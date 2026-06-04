package com.avaya.eproject.iso.sow.ipt.handler;

import com.avaya.eproject.iso.sow.ipt.model.IptNode;
import com.avaya.eproject.iso.sow.lifecycle.InterviewContext;

/**
 * Strategy for one IPT SubCategory, porting the legacy {@code scHandlers} registry entries.
 * Each handler maps a SubCategory's {@code Question} elements into interview/offer state on the
 * {@link InterviewContext} (legacy {@code processQuestion}/{@code getQuestionMapping}).
 *
 * @see SubCategoryHandlerRegistry
 */
public interface SubCategoryHandler {

    /** The IPT SubCategory name this handler is registered for (legacy {@code registerHandler(iptName, ...)}). */
    String iptName();

    /** Map the SubCategory into interview data. */
    void handle(IptNode subCategory, InterviewContext ctx);
}
