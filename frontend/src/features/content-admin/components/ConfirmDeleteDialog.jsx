import { useEffect, useId, useRef } from "react";

export default function ConfirmDeleteDialog({
  open,
  title,
  description,
  confirmLabel = "Delete",
  busy = false,
  onCancel,
  onConfirm,
}) {
  const dialogRef = useRef(null);
  const titleId = useId();
  const descriptionId = useId();

  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog) return;
    if (open) {
      if (!dialog.open && typeof dialog.showModal === "function") {
        dialog.showModal();
      }
    } else if (dialog.open && typeof dialog.close === "function") {
      dialog.close();
    }
  }, [open]);

  function handleCancel(event) {
    event.preventDefault();
    if (!busy) onCancel?.();
  }

  return (
    <dialog
      ref={dialogRef}
      className="admin-confirm-dialog"
      aria-labelledby={titleId}
      aria-describedby={descriptionId}
      onCancel={handleCancel}
    >
      <div className="admin-dialog-body">
        <span className="eyebrow admin-dialog-eyebrow">CONFIRM DELETION</span>
        <h1 id={titleId} className="admin-dialog-title">
          {title || "Delete item?"}
        </h1>
        <p id={descriptionId} className="admin-dialog-description">
          {description || "This action cannot be undone."}
        </p>
        <div className="admin-dialog-actions">
          <button
            type="button"
            className="secondary-button"
            autoFocus
            disabled={busy}
            onClick={() => onCancel?.()}
          >
            Cancel
          </button>
          <button
            type="button"
            className="danger-button"
            disabled={busy}
            onClick={() => onConfirm?.()}
          >
            {busy ? "Deleting…" : confirmLabel}
          </button>
        </div>
      </div>
    </dialog>
  );
}
