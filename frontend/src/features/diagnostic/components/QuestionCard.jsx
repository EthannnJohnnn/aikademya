export default function QuestionCard({ question, selectedChoiceId, onChoiceSelect }) {
  return (
    <fieldset className="question-card">
      <legend>{question.prompt}</legend>
      <div className="question-choices">
        {question.choices.map((choice) => (
          <label className={`question-choice${selectedChoiceId === choice.choiceId ? " selected" : ""}`} key={choice.choiceId}>
            <input
              type="radio"
              name={`question-${question.questionId}`}
              value={choice.choiceId}
              checked={selectedChoiceId === choice.choiceId}
              onChange={() => onChoiceSelect(choice.choiceId)}
            />
            <span>{choice.label}</span>
          </label>
        ))}
      </div>
    </fieldset>
  );
}
