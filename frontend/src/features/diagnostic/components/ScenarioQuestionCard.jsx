import QuestionChoiceList from "./QuestionChoiceList";

export default function ScenarioQuestionCard({ question, selectedChoiceId, onChoiceSelect }) {
  return (
    <fieldset className="question-card scenario-card">
      <legend>Scenario question</legend>
      <div className="scenario-situation">
        <h2>Situation</h2>
        <p>{question.prompt}</p>
      </div>
      <fieldset className="scenario-choices">
        <legend>Choose your preferred response</legend>
        <QuestionChoiceList
          question={question}
          selectedChoiceId={selectedChoiceId}
          onChoiceSelect={onChoiceSelect}
        />
      </fieldset>
    </fieldset>
  );
}
