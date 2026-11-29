import { EMPTY, expand, map, Observable, reduce } from 'rxjs';

export function readPages<T>(getPage: (page: number) => Observable<T[]>): Observable<T[]> {
  const read = (page: number) => getPage(page).pipe(map((rows) => ({ page, rows })));
  return read(0).pipe(
    expand(({ page, rows }) => rows.length === 100 ? read(page + 1) : EMPTY),
    reduce((all, { rows }) => all.concat(rows), [] as T[]),
  );
}
