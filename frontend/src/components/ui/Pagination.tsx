import { LuChevronLeft, LuChevronRight } from "react-icons/lu";
import { Button } from "./Button";

/** Zero-based page control with a result summary. */
export function Pagination({
  page,
  size,
  totalElements,
  totalPages,
  onChange,
}: {
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  onChange: (page: number) => void;
}) {
  if (totalElements === 0) {
    return null;
  }
  const from = page * size + 1;
  const to = Math.min(totalElements, (page + 1) * size);
  return (
    <div className="mt-5 flex flex-wrap items-center justify-between gap-3 text-sm text-muted">
      <p>
        Showing <span className="font-semibold text-foreground">{from}</span> to{" "}
        <span className="font-semibold text-foreground">{to}</span> of{" "}
        <span className="font-semibold text-foreground">{totalElements}</span>
      </p>
      {totalPages > 1 && (
        <div className="flex items-center gap-2">
          <Button variant="secondary" size="sm" icon={<LuChevronLeft className="size-4" />} disabled={page === 0} onClick={() => onChange(page - 1)}>
            Previous
          </Button>
          <span className="px-1 tabular-nums">
            {page + 1} / {totalPages}
          </span>
          <Button variant="secondary" size="sm" disabled={page + 1 >= totalPages} onClick={() => onChange(page + 1)}>
            Next
            <LuChevronRight className="size-4" />
          </Button>
        </div>
      )}
    </div>
  );
}
