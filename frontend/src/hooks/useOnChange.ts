import { useState } from "react";

/**
 * Runs {@code handler} during render when {@code value} changes, so state can be reset without an effect.
 * This is React's documented "adjust state while rendering" pattern: the handler may only set this component's own state.
 */
export function useOnChange<T>(value: T, handler: (next: T) => void): void {
  const [previous, setPrevious] = useState(value);
  if (!Object.is(previous, value)) {
    setPrevious(value);
    handler(value);
  }
}
