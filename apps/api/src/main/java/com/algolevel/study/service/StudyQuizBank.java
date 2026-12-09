package com.algolevel.study.service;

import com.algolevel.study.dto.StudyDtos.StudyOption;
import com.algolevel.study.dto.StudyDtos.StudyQuestionPublic;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class StudyQuizBank {

    public record InternalQuestion(
            String id,
            String algorithmSlug,
            String prompt,
            List<StudyOption> options,
            String correctKey) {
        public StudyQuestionPublic toPublic() {
            return new StudyQuestionPublic(id, algorithmSlug, prompt, options);
        }
    }

    private static final List<InternalQuestion> PRE_QUIZ =
            List.of(
                    new InternalQuestion(
                            "pre-bs-1",
                            "binary-search",
                            "What precondition must hold on the input array before Binary Search"
                                    + " can run correctly?",
                            List.of(
                                    new StudyOption("a", "Elements are unique"),
                                    new StudyOption("b", "Array is sorted"),
                                    new StudyOption("c", "Length is a power of 2"),
                                    new StudyOption("d", "Values are positive integers")),
                            "b"),
                    new InternalQuestion(
                            "pre-bs-2",
                            "binary-search",
                            "What is the worst-case time complexity of Binary Search on n"
                                    + " elements?",
                            List.of(
                                    new StudyOption("a", "O(1)"),
                                    new StudyOption("b", "O(log n)"),
                                    new StudyOption("c", "O(n)"),
                                    new StudyOption("d", "O(n log n)")),
                            "b"),
                    new InternalQuestion(
                            "pre-ms-1",
                            "merge-sort",
                            "Which algorithmic paradigm does Merge Sort use?",
                            List.of(
                                    new StudyOption("a", "Greedy"),
                                    new StudyOption("b", "Divide and Conquer"),
                                    new StudyOption("c", "Backtracking"),
                                    new StudyOption("d", "Sliding Window")),
                            "b"),
                    new InternalQuestion(
                            "pre-ms-2",
                            "merge-sort",
                            "What is the auxiliary space complexity of standard top-down array"
                                    + " Merge Sort?",
                            List.of(
                                    new StudyOption("a", "O(1)"),
                                    new StudyOption("b", "O(log n)"),
                                    new StudyOption("c", "O(n)"),
                                    new StudyOption("d", "O(n^2)")),
                            "c"));

    private static final Map<String, List<InternalQuestion>> STUDY_QUIZZES =
            Map.of(
                    "binary-search",
                    List.of(
                            new InternalQuestion(
                                    "s-bs-1",
                                    "binary-search",
                                    "When searching for target in [low..high] where arr[mid] <"
                                            + " target, how should pointers update?",
                                    List.of(
                                            new StudyOption("a", "high = mid - 1"),
                                            new StudyOption("b", "low = mid + 1"),
                                            new StudyOption("c", "low = mid"),
                                            new StudyOption("d", "high = mid")),
                                    "b"),
                            new InternalQuestion(
                                    "s-bs-2",
                                    "binary-search",
                                    "Why is mid = low + (high - low) / 2 preferred over (low +"
                                            + " high) / 2 in typed languages?",
                                    List.of(
                                            new StudyOption("a", "Avoids integer overflow"),
                                            new StudyOption("b", "Faster division"),
                                            new StudyOption("c", "Works on unsorted arrays"),
                                            new StudyOption("d", "Reduces space complexity")),
                                    "a"),
                            new InternalQuestion(
                                    "s-bs-3",
                                    "binary-search",
                                    "With loop condition while (low <= high), when does an"
                                            + " unsuccessful search terminate?",
                                    List.of(
                                            new StudyOption("a", "low == high"),
                                            new StudyOption("b", "low > high"),
                                            new StudyOption("c", "mid == 0"),
                                            new StudyOption("d", "high == n")),
                                    "b"),
                            new InternalQuestion(
                                    "s-bs-4",
                                    "binary-search",
                                    "To find the first (leftmost) index of a duplicate target when"
                                            + " arr[mid] == target, you should:",
                                    List.of(
                                            new StudyOption("a", "Return mid immediately"),
                                            new StudyOption(
                                                    "b", "Record mid and set high = mid - 1"),
                                            new StudyOption(
                                                    "c", "Record mid and set low = mid + 1"),
                                            new StudyOption("d", "Restart from index 0")),
                                    "b"),
                            new InternalQuestion(
                                    "s-bs-5",
                                    "binary-search",
                                    "Approximately how many comparisons does Binary Search need at"
                                            + " most for 1,024 sorted elements?",
                                    List.of(
                                            new StudyOption("a", "5"),
                                            new StudyOption("b", "11"),
                                            new StudyOption("c", "512"),
                                            new StudyOption("d", "1024")),
                                    "b")),
                    "merge-sort",
                    List.of(
                            new InternalQuestion(
                                    "s-ms-1",
                                    "merge-sort",
                                    "What is the recursion base case in top-down Merge Sort?",
                                    List.of(
                                            new StudyOption("a", "Subarray length <= 1"),
                                            new StudyOption("b", "Subarray length == 2"),
                                            new StudyOption("c", "Array is already reverse-sorted"),
                                            new StudyOption("d", "Pivot equals mid")),
                                    "a"),
                            new InternalQuestion(
                                    "s-ms-2",
                                    "merge-sort",
                                    "What is the worst-case time complexity of Merge Sort?",
                                    List.of(
                                            new StudyOption("a", "O(n)"),
                                            new StudyOption("b", "O(n log n)"),
                                            new StudyOption("c", "O(n^2)"),
                                            new StudyOption("d", "O(log n)")),
                                    "b"),
                            new InternalQuestion(
                                    "s-ms-3",
                                    "merge-sort",
                                    "How does Merge Sort preserve stability when left[i] =="
                                            + " right[j] during merge?",
                                    List.of(
                                            new StudyOption("a", "Take from right[j] first"),
                                            new StudyOption("b", "Take from left[i] first"),
                                            new StudyOption("c", "Skip both elements"),
                                            new StudyOption("d", "Swap left and right")),
                                    "b"),
                            new InternalQuestion(
                                    "s-ms-4",
                                    "merge-sort",
                                    "How many levels deep is the recursion tree of Merge Sort on n"
                                            + " elements?",
                                    List.of(
                                            new StudyOption("a", "O(1)"),
                                            new StudyOption("b", "O(log n)"),
                                            new StudyOption("c", "O(n)"),
                                            new StudyOption("d", "O(n log n)")),
                                    "b"),
                            new InternalQuestion(
                                    "s-ms-5",
                                    "merge-sort",
                                    "At each level of the Merge Sort recursion tree, what is the"
                                            + " total work performed across all merges?",
                                    List.of(
                                            new StudyOption("a", "O(1)"),
                                            new StudyOption("b", "O(log n)"),
                                            new StudyOption("c", "O(n)"),
                                            new StudyOption("d", "O(n^2)")),
                                    "c")));

    public List<StudyQuestionPublic> getPreQuizPublic() {
        return PRE_QUIZ.stream().map(InternalQuestion::toPublic).toList();
    }

    public List<InternalQuestion> getPreQuizInternal() {
        return PRE_QUIZ;
    }

    public List<StudyQuestionPublic> getStudyQuizPublic(String algorithmSlug) {
        List<InternalQuestion> questions = STUDY_QUIZZES.get(algorithmSlug);
        if (questions == null) {
            return List.of();
        }
        return questions.stream().map(InternalQuestion::toPublic).toList();
    }

    public List<InternalQuestion> getStudyQuizInternal(String algorithmSlug) {
        return STUDY_QUIZZES.getOrDefault(algorithmSlug, List.of());
    }
}
