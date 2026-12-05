import QuestionCard from "./QuestionCard";
import ScenarioQuestionCard from "./ScenarioQuestionCard";

export default function AssessmentQuestion({ question, selectedChoiceId, onChoiceSelect }) {
  const QuestionComponent = question.questionType === "SCENARIO" ? ScenarioQuestionCard : QuestionCard;

  return (
    <QuestionComponent
      question={question}
      selectedChoiceId={selectedChoiceId}
      onChoiceSelect={onChoiceSelect}
    />
  );
}
