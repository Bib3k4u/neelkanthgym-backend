import { useEffect, useState } from "react";

/**
 * Country / state / city lists. The data set is large, so it is loaded on first use and cached,
 * keeping it out of the main bundle.
 */
type Csc = typeof import("country-state-city");

let loading: Promise<Csc> | null = null;
let loaded: Csc | null = null;

function load(): Promise<Csc> {
  loading ??= import("country-state-city").then((m) => (loaded = m));
  return loading;
}

export function useGeoData(): Csc | null {
  const [data, setData] = useState<Csc | null>(loaded);
  useEffect(() => {
    if (!loaded) {
      void load().then(setData);
    }
  }, []);
  return data;
}

export interface GeoOption {
  value: string;
  label: string;
}

/** Keeps a stored value selectable even if it is not in the list (older records, free-typed cities). */
export function withCurrent(options: GeoOption[], current: string): GeoOption[] {
  return current && !options.some((o) => o.value === current) ? [{ value: current, label: current }, ...options] : options;
}
