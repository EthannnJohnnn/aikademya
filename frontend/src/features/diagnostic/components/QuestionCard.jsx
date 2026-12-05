import QuestionChoiceList from "./QuestionChoiceList";

export default function QuestionCard({ question, selectedChoiceId, onChoiceSelect }) {
  return (
    <fieldset className="question-card">
      <legend>{question.prompt}</legend>
      <QuestionChoiceList question={question} selectedChoiceId={selectedChoiceId} onChoiceSelect={onChoiceSelect} />
    </fieldset>
  );
}
