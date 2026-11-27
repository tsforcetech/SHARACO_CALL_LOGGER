import test from 'node:test';
import assert from 'node:assert/strict';
import {matchesLeadFilters as match} from '../lib/lead-filters.ts';
const stamp=(s)=>new Date(s).getTime();
test('date boundaries include the entire final day and exclude missing dates',()=>{
 const f={from:'2026-11-27',to:'2026-11-27'};
 assert.equal(match({createdAt:stamp('2026-11-27T00:00:00')},f),true);
 assert.equal(match({createdAt:stamp('2026-11-27T23:59:59.999')},f),true);
 assert.equal(match({createdAt:stamp('2026-11-28T00:00:00')},f),false);
 assert.equal(match({},f),false);
 assert.equal(match({importStartedAt:stamp('2026-11-27T12:00:00')},f),true);
 assert.equal(match({createdAt:stamp('2026-11-27T12:00:00')},{...f,dateField:'lastContactAt'}),false);
 assert.equal(match({createdAt:stamp('2026-11-27T12:00:00')},{from:'2026-11-28',to:'2026-11-27'}),false);
});
test('filters combine and reset without altering the records',()=>{
 const row={assignedTo:'a',status:'interested',priority:'high',tags:['vip'],companyName:'Acme'};
 assert.equal(match(row,{assignedTo:'a',status:'interested',tags:'vip'}),true);
 assert.equal(match(row,{assignedTo:'b',status:'interested'}),false);
 assert.equal(match(row,{assignedTo:'__none__'}),false);
 assert.equal(match({}, {assignedTo:'__none__',tags:'__none__',status:'new'}),true);
 assert.equal(match(row,{}),true);
});
test('follow-up and availability filters use precise time boundaries',()=>{
 const now=stamp('2026-11-27T12:00:00');
 assert.equal(match({nextFollowUpAt:now-1},{followUp:'overdue'},now),true);
 assert.equal(match({nextFollowUpAt:now},{followUp:'overdue'},now),false);
 assert.equal(match({nextFollowUpAt:now},{followUp:'upcoming'},now),true);
 assert.equal(match({nextFollowUpAt:stamp('2026-11-28T00:00:00')},{followUp:'today'},now),false);
 assert.equal(match({}, {followUp:'none'},now),true);
 assert.equal(match({doNotCall:true},{availability:'active'}),false);
 assert.equal(match({terminal:true},{availability:'terminal'}),true);
});
