package org.antlr.intellij.plugin.actions;

import consulo.annotation.access.RequiredReadAction;
import consulo.codeEditor.*;
import consulo.codeEditor.markup.MarkupModel;
import consulo.codeEditor.markup.RangeHighlighter;
import consulo.language.editor.LangDataKeys;
import consulo.language.editor.PlatformDataKeys;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.ui.ex.action.AnActionEvent;
import consulo.ui.ex.action.Presentation;
import consulo.virtualFileSystem.VirtualFile;
import org.antlr.intellij.plugin.ANTLRv4FileType;
import org.antlr.intellij.plugin.profiler.ProfilerPanel;
import org.antlr.intellij.plugin.psi.*;
import org.antlr.v4.runtime.atn.DecisionEventInfo;
import org.jetbrains.annotations.NotNull;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

public class MyActionUtils {
    public static void selectedFileIsGrammar(AnActionEvent e) {
        VirtualFile vFile = getGrammarFileFromEvent(e);
        e.getPresentation().setEnabledAndVisible(vFile != null);
    }

    public static VirtualFile getGrammarFileFromEvent(AnActionEvent e) {
        VirtualFile[] files = e.getData(LangDataKeys.VIRTUAL_FILE_ARRAY);
        if (files == null || files.length == 0) {
            return null;
        }
        VirtualFile vFile = files[0];
        if (vFile != null && vFile.getFileType() == ANTLRv4FileType.INSTANCE) {
            return vFile;
        }
        return null;
    }

    public static int getMouseOffset(MouseEvent mouseEvent, Editor editor) {
        Point point = new Point(mouseEvent.getPoint());
        LogicalPosition pos = editor.xyToLogicalPosition(point);
        return editor.logicalPositionToOffset(pos);
    }

    public static void moveCursor(Editor editor, int cursorOffset) {
        CaretModel caretModel = editor.getCaretModel();
        caretModel.moveToOffset(cursorOffset);
        ScrollingModel scrollingModel = editor.getScrollingModel();
        scrollingModel.scrollToCaret(ScrollType.MAKE_VISIBLE);
        editor.getContentComponent().requestFocus();
    }

    @NotNull
    public static List<RangeHighlighter> getRangeHighlightersAtOffset(Editor editor, int offset) {
        MarkupModel markupModel = editor.getMarkupModel();
        // collect all highlighters and combine to make a single tool tip
        List<RangeHighlighter> highlightersAtOffset = new ArrayList<>();
        for (RangeHighlighter r : markupModel.getAllHighlighters()) {
            int a = r.getStartOffset();
            int b = r.getEndOffset();
            if (offset >= a && offset < b) { // cursor is over some kind of highlighting
                highlightersAtOffset.add(r);
            }
        }
        return highlightersAtOffset;
    }

    public static <T extends DecisionEventInfo> T getHighlighterWithDecisionEventType(
        List<RangeHighlighter> highlighters,
        Class<T> decisionEventType
    ) {
        for (RangeHighlighter r : highlighters) {
            DecisionEventInfo eventInfo = r.getUserData(ProfilerPanel.DECISION_EVENT_INFO_KEY);
            if (eventInfo != null && eventInfo.getClass() == decisionEventType) {
                return decisionEventType.cast(eventInfo);
            }
        }
        return null;
    }

    @RequiredReadAction
    public static ParserRuleRefNode getParserRuleSurroundingRef(AnActionEvent e) {
        return getParserRuleSurroundingRef(getSelectedPsiElement(e));
    }

    @RequiredReadAction
    public static ParserRuleRefNode getParserRuleSurroundingRef(PsiElement element) {
        return getRuleSurroundingRef(element, ParserRuleSpecNode.class, ParserRuleRefNode.class);
    }

    @RequiredReadAction
    public static LexerRuleRefNode getLexerRuleSurroundingRef(AnActionEvent e) {
        return getLexerRuleSurroundingRef(getSelectedPsiElement(e));
    }

    @RequiredReadAction
    public static LexerRuleRefNode getLexerRuleSurroundingRef(PsiElement element) {
        return getRuleSurroundingRef(element, LexerRuleSpecNode.class, LexerRuleRefNode.class);
    }

    @RequiredReadAction
    private static <T extends GrammarElementRefNode> T getRuleSurroundingRef(
        PsiElement element,
        Class<? extends RuleSpecNode> ruleSpecNodeClass,
        Class<T> ruleRefClass
    ) {
        RuleSpecNode ruleSpecNode = getRuleSurroundingRef(element, ruleSpecNodeClass);
        if (ruleSpecNode == null) {
            return null;
        }
        // find the name of rule under specified node
        return PsiTreeUtil.findChildOfType(ruleSpecNode, ruleRefClass);
    }

    @RequiredReadAction
    private static RuleSpecNode getRuleSurroundingRef(PsiElement selectedPsiNode, Class<? extends RuleSpecNode> ruleSpecNodeClass) {
        if (selectedPsiNode == null) { // didn't select a node in parse tree
            return null;
        }

        // find root of rule def (non-strict: also checks selectedPsiNode itself); null if not in a rule
        return (RuleSpecNode) PsiTreeUtil.findFirstParent(selectedPsiNode, psiElement -> psiElement.getClass() == ruleSpecNodeClass);
    }

    @RequiredReadAction
    public static PsiElement getSelectedPsiElement(AnActionEvent e) {
        Editor editor = e.getData(PlatformDataKeys.EDITOR);

        if (editor == null) { // not in editor
            PsiElement selectedNavElement = e.getData(LangDataKeys.PSI_ELEMENT);
            // in nav bar?
            return selectedNavElement instanceof ParserRuleRefNode ? selectedNavElement : null;
        }

        // in editor
        PsiFile file = e.getData(LangDataKeys.PSI_FILE);
        if (file == null) {
            return null;
        }

        return file.findElementAt(editor.getCaretModel().getOffset());
    }

    /**
     * Only show if selection is a lexer or parser rule
     */
    @RequiredReadAction
    public static void showOnlyIfSelectionIsRule(AnActionEvent e, String title) {
        Presentation presentation = e.getPresentation();
        VirtualFile grammarFile = getGrammarFileFromEvent(e);
        if (grammarFile == null) {
            presentation.setEnabled(false);
            return;
        }

        PsiElement el = getSelectedPsiElement(e);
        if (el == null) {
            presentation.setEnabled(false);
            return;
        }

        ParserRuleRefNode parserRule = getParserRuleSurroundingRef(el);
        LexerRuleRefNode lexerRule = getLexerRuleSurroundingRef(el);

        if (lexerRule != null && el instanceof LexerRuleRefNode
            || parserRule != null && el instanceof ParserRuleRefNode) {
            String ruleName = el.getText();
            presentation.setText(String.format(title, ruleName));
        }
        else {
            presentation.setEnabled(false);
        }
    }
}
