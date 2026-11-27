type Data = Record<string, unknown>;
export type LeadFilters = Record<string, string>;
export function matchesLeadFilters(row: Data, filters: LeadFilters, now = Date.now()): boolean {
  const {from, to, dateField = 'createdAt', followUp, availability, ...fields} = filters;
  if (from && to && from > to) return false;
  if (from || to) {
    const stamp = Number(row[dateField] || (dateField === 'createdAt' ? row.importStartedAt : 0));
    if (!stamp || !Number.isFinite(stamp)) return false;
    const d = new Date(stamp);
    const day = `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}`;
    if (from && day < from || to && day > to) return false;
  }
  for (const [key, value] of Object.entries(fields)) {
    if (!value) continue;
    const actual = row[key] || (key === 'status' ? 'new' : '');
    if (value === '__none__' ? !!actual && (!Array.isArray(actual) || actual.length > 0) : Array.isArray(actual) ? !actual.includes(value) : String(actual) !== value) return false;
  }
  const due = Number(row.nextFollowUpAt || 0);
  const start = new Date(now); start.setHours(0,0,0,0);
  const end = new Date(start); end.setDate(end.getDate()+1);
  if (followUp === 'none' && due > 0 || followUp === 'scheduled' && due <= 0 || followUp === 'overdue' && !(due > 0 && due < now) || followUp === 'today' && !(due >= +start && due < +end) || followUp === 'upcoming' && !(due >= now)) return false;
  if (availability === 'active' && (row.terminal || row.doNotCall) || availability === 'terminal' && !row.terminal || availability === 'doNotCall' && !row.doNotCall) return false;
  return true;
}
