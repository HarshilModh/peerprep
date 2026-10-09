-- Seed question bank: 2 questions per (topic, difficulty). Generated once; append new
-- questions in a later migration rather than editing this one.

insert into questions (id, topic, difficulty, title, prompt, hints, rubric, follow_ups, created_at)
values
    ('01a0c450-6c00-7ac6-957f-43df93efd3ca', 'ALGORITHMS', 'EASY', $q$Pair With Target Sum$q$, $q$Given an array of integers `nums` and an integer `target`, return the indices of the two
distinct elements that add up to `target`. Assume exactly one valid pair exists.

Example: nums = [4, 9, 1, 7], target = 8  ->  [2, 3]$q$, $q$Brute force checks every pair in O(n^2) — can you avoid the inner loop?
While scanning, what would you need to have already seen to finish the pair?
A hash map from value -> index gives O(1) lookups of the complement.$q$, $q$Clarifies duplicates / negative numbers / what to return if no pair exists
States brute force first, then improves to O(n) time with a hash map
Handles the case where the complement is the current element itself
Tests with a small example out loud before declaring done$q$, $q$What if the array is sorted — can you do it in O(1) extra space?
Return all unique pairs instead of one.
What changes if the input is a stream that doesn't fit in memory?$q$, now()),
    ('01a0c450-6c01-772d-a09f-7dd0fe72ad14', 'ALGORITHMS', 'EASY', $q$Balanced Brackets$q$, $q$Given a string containing only the characters `()[]{}`, decide whether every bracket is
closed by the same type of bracket in the correct order.

Examples: "([]{})" -> true,  "(]" -> false,  "((" -> false$q$, $q$Think about which bracket must be closed next at any moment.
A stack of open brackets models 'most recent unclosed' naturally.
Don't forget the leftover-open-brackets check at the end.$q$, $q$Identifies the stack as the natural structure and explains why
Handles early exit on a mismatched or unexpected closing bracket
Checks the stack is empty at the end
O(n) time / O(n) space stated correctly$q$, $q$Return the index of the first error instead of a boolean.
Allow other characters in the string and ignore them.
What is the minimum number of insertions to make it balanced?$q$, now()),
    ('01a0c450-6c02-75ff-af0a-ec78a55ae46b', 'ALGORITHMS', 'MEDIUM', $q$Merge Overlapping Intervals$q$, $q$You are given a list of closed intervals `[start, end]` in arbitrary order. Merge all
overlapping intervals and return the result sorted by start.

Example: [[8,10],[1,3],[2,6],[15,18]] -> [[1,6],[8,10],[15,18]]$q$, $q$Would the problem be easier if the intervals were sorted?
After sorting by start, an interval overlaps the previous merged one iff start <= lastEnd.
When merging, the new end is max(lastEnd, end) — not just end.$q$, $q$Asks whether touching intervals like [1,2],[2,3] count as overlapping
Sorts by start and justifies why one pass is then sufficient
Uses max() for the merged end (catches nested intervals)
Complexity: O(n log n) time, O(n) output space$q$, $q$Insert one new interval into an already-merged sorted list in O(n).
Given meeting intervals, what is the minimum number of rooms needed?
How would you do this if intervals arrive as a stream?$q$, now()),
    ('01a0c450-6c03-72b3-a4e8-1985e2f38752', 'ALGORITHMS', 'MEDIUM', $q$Longest Substring Without Repeats$q$, $q$Given a string `s`, return the length of the longest substring that contains no repeated
characters.

Examples: "abcabcbb" -> 3 ("abc"),  "bbbbb" -> 1,  "pwwkew" -> 3 ("wke")$q$, $q$Every substring check from scratch is O(n^2) or worse — can you reuse work?
Keep a window [left, right] that is always repeat-free and grow it to the right.
Store the last index of each character to jump `left` forward in one step.$q$, $q$Recognises the sliding-window pattern
Moves the left pointer correctly (never backwards) on a repeat
Tracks the best length at the right moment
Explains O(n) time and O(alphabet) space$q$, $q$Return the substring itself, not only its length.
Allow at most k distinct characters instead of no repeats.
What changes for a Unicode string with surrogate pairs?$q$, now()),
    ('01a0c450-6c04-7ca3-9851-2891d685941d', 'ALGORITHMS', 'HARD', $q$Running Median of a Stream$q$, $q$Design a structure that receives integers one at a time and can report the median of all
numbers seen so far at any point.

Implement `add(int x)` and `median() -> double`. Aim for better than O(n) per operation.$q$, $q$Sorting after every insert is O(n log n) per add — too slow.
Split the numbers into a lower half and an upper half.
A max-heap for the lower half and a min-heap for the upper half, kept balanced in size.$q$, $q$Proposes the two-heap design and explains the invariant between them
Rebalances so sizes differ by at most one
Handles even vs. odd counts in median()
O(log n) add and O(1) median stated and justified$q$, $q$Support removing an arbitrary previously-added number (sliding window median).
If all values are in [0, 100], can you do better?
How would you approximate the median over billions of values across machines?$q$, now()),
    ('01a0c450-6c05-7368-95e9-8b5bf2e272f9', 'ALGORITHMS', 'HARD', $q$Minimum Covering Window$q$, $q$Given strings `s` and `t`, return the shortest substring of `s` that contains every
character of `t` (including duplicates). Return "" if no such window exists.

Example: s = "ADOBECODEBANC", t = "ABC" -> "BANC"$q$, $q$Count what you still need from `t` in a map.
Expand the right edge until the window is valid, then shrink from the left while it stays valid.
Track a single 'missing' counter so validity checks are O(1).$q$, $q$Clarifies case sensitivity and duplicates in t
Implements expand-then-contract correctly without off-by-one errors
Keeps validity checking O(1) instead of re-scanning the map
Overall O(|s| + |t|) time$q$, $q$Return all minimal windows.
The characters of t must appear in order (subsequence) — how does it change?
What if s is too large for memory and arrives in chunks?$q$, now()),
    ('01a0c450-6c06-7448-a098-3d9d2035ef04', 'SYSTEM_DESIGN', 'EASY', $q$Design a URL Shortener$q$, $q$Design a service like a link shortener: users submit a long URL and get a short code;
visiting the short link redirects to the original URL.

Assume 100M new links per month and a read:write ratio of 100:1.$q$, $q$Start with the API and a back-of-the-envelope estimate of storage and QPS.
How will you generate short codes — counter + base62, hashing, or random?
The redirect path is read-heavy: where does caching go?$q$, $q$Gathers requirements (custom aliases? expiry? analytics?) before designing
Reasonable capacity estimate (storage for ~5 years, peak read QPS)
Code generation strategy with collision handling explained
Caching + choice of 301 vs 302 redirect discussed
Identifies the single points of failure and how to remove them$q$, $q$How do you add click analytics without slowing down redirects?
How would you prevent abuse (spam / phishing links)?
Make it work across three regions.$q$, now()),
    ('01a0c450-6c07-75ac-a82f-31ed0d86651a', 'SYSTEM_DESIGN', 'EASY', $q$Design an API Rate Limiter$q$, $q$Design a rate limiter that sits in front of a public API and limits each API key to
N requests per minute. Multiple API server instances run behind a load balancer.$q$, $q$Compare fixed window, sliding window log, sliding window counter, and token bucket.
With many API instances, where does the counter state live?
What happens to requests if the rate-limit store is down?$q$, $q$Explains at least two algorithms and their trade-offs (burstiness, memory)
Chooses a shared store (e.g. Redis) and uses atomic operations
Returns proper responses (429 + Retry-After headers)
Discusses fail-open vs fail-closed$q$, $q$Different limits per plan tier — how is config distributed?
Limit by user across multiple API keys.
How do you keep latency overhead under 1ms?$q$, now()),
    ('01a0c450-6c08-7905-b9c9-727ff5417a87', 'SYSTEM_DESIGN', 'MEDIUM', $q$Design a Chat Messaging Service$q$, $q$Design a 1:1 and small-group chat service (groups up to 100 people). Messages must be
delivered in order per conversation, and users can be offline for days.$q$, $q$Which protocol keeps a live connection to clients?
How does a message reach a recipient connected to a different server?
Ordering is per conversation — what generates the sequence?$q$, $q$Clear data model for conversations, members and messages
Connection layer (WebSocket gateways) + routing between servers
Per-conversation ordering and idempotent delivery (client message ids)
Offline delivery / sync from last-seen sequence
Read receipts or presence handled without overloading the system$q$, $q$Add end-to-end encryption — what changes on the server?
Support groups of 100k members (channels).
How do you search message history?$q$, now()),
    ('01a0c450-6c09-7196-9e60-bd97b5ede3b6', 'SYSTEM_DESIGN', 'MEDIUM', $q$Design a Notification Service$q$, $q$Design a service other teams call to send notifications to users via push, email and SMS.
It must respect user preferences, avoid duplicates, and handle provider outages.$q$, $q$Decouple the API that accepts requests from the workers that deliver them.
Where are user preferences and quiet hours checked?
Providers fail — how do retries avoid double-sending?$q$, $q$Queue-based architecture with per-channel workers
Idempotency keys to prevent duplicate sends
Retry with backoff + dead-letter handling
Rate limiting / batching to protect users from spam
Observability: delivery status tracking$q$, $q$Support scheduled notifications (send at 9am local time).
How do you roll out a template change safely?
Prioritise password-reset emails over marketing.$q$, now()),
    ('01a0c450-6c0a-7a68-9ea5-61dadab4b64f', 'SYSTEM_DESIGN', 'HARD', $q$Design Ride-Hailing Dispatch$q$, $q$Design the matching core of a ride-hailing app: riders request a ride, nearby drivers
receive offers, and exactly one driver gets each ride. Drivers send location every 4s.$q$, $q$How do you find drivers near a point efficiently? (geohash, quadtree, H3)
Location updates are a very high write rate — what store fits?
Two drivers accept the same ride at the same moment: who wins, and how is it enforced?$q$, $q$Estimates write QPS from location pings and designs for it
Spatial indexing approach explained with its trade-offs
Exactly-once assignment enforced by a single authority (conditional write / lock)
Handles driver timeouts and re-offering
Partitioning by city/region discussed$q$, $q$How do you do surge pricing in near-real time?
Support ride pooling (multiple riders per car).
What happens when a whole region's datacenter fails?$q$, now()),
    ('01a0c450-6c0b-713d-899e-50dd3cedec29', 'SYSTEM_DESIGN', 'HARD', $q$Design a Collaborative Document Editor$q$, $q$Design a real-time collaborative text editor where many users can edit the same document
simultaneously and see each other's cursors, with offline editing support.$q$, $q$Naive last-write-wins loses edits — what are the conflict-resolution options?
Compare Operational Transformation and CRDTs.
How are documents stored so loading a big doc is fast?$q$, $q$Explains the concurrent-edit problem with a concrete example
Chooses OT or CRDT and justifies it (server authority, offline support)
Session/connection architecture for broadcasting operations
Snapshot + operation log storage
Presence (cursors) kept separate from durable document state$q$, $q$Add version history and restore.
How do you handle permissions changing mid-session?
Scale to a document with 500 simultaneous editors.$q$, now()),
    ('01a0c450-6c0c-7c6f-bc69-b1e4ae0752be', 'BEHAVIORAL', 'EASY', $q$A Project You're Proud Of$q$, $q$Tell me about a project you're proud of. What was your role, what did you build, and what
was the outcome?$q$, $q$Use STAR: Situation, Task, Action, Result.
Say 'I', not only 'we' — what did YOU do?
Quantify the result if you can.$q$, $q$Clear context in under a minute
Specific personal contributions, not just team achievements
Technical depth appropriate to the role
Measurable or concrete outcome
Reflects on what they would do differently$q$, $q$What was the hardest technical decision in that project?
Who disagreed with you, and how did you resolve it?
If you had two more months, what would you add?$q$, now()),
    ('01a0c450-6c0d-74fe-83d2-a46c1562a7f4', 'BEHAVIORAL', 'EASY', $q$Learning Something Fast$q$, $q$Describe a time you had to learn a new technology or domain quickly to get something done.
How did you approach it?$q$, $q$Pick a real deadline-driven example.
Explain your learning strategy, not only that you learned it.
End with the result and what you'd reuse next time.$q$, $q$Concrete situation with real time pressure
Deliberate learning approach (docs, prototypes, asking experts)
Knew when to ask for help
Result plus a transferable lesson$q$, $q$What resources were least useful?
How do you keep up with new technologies day to day?
Tell me about something you tried to learn and gave up on.$q$, now()),
    ('01a0c450-6c0e-72c2-ae8c-f69ac5d5fc67', 'BEHAVIORAL', 'MEDIUM', $q$Disagreeing With a Teammate$q$, $q$Tell me about a time you strongly disagreed with a teammate or your manager on a technical
decision. What happened?$q$, $q$Choose a disagreement about substance, not personalities.
Show you understood the other side's reasoning.
The outcome can be that you were wrong — say what you learned.$q$, $q$Describes the disagreement fairly, including the other viewpoint
Used data, prototypes or experiments rather than authority
Maintained the working relationship
Commits to the final decision (disagree and commit)
Honest reflection$q$, $q$What would have happened if you had not spoken up?
Tell me about a time you changed your mind.
How do you handle a disagreement with someone more senior?$q$, now()),
    ('01a0c450-6c0f-7290-bfa4-7522971885bd', 'BEHAVIORAL', 'MEDIUM', $q$Missing a Deadline$q$, $q$Tell me about a time you were at risk of missing — or did miss — an important deadline.
What did you do?$q$, $q$When did you realise it was at risk, and who did you tell?
What trade-offs (scope, quality, time) did you make?
What changed in how you plan afterwards?$q$, $q$Raised the risk early and communicated clearly
Made explicit trade-offs instead of silently cutting quality
Takes ownership without blaming others
Concrete process change afterwards$q$, $q$How do you estimate work now?
Tell me about a time you pushed back on an unrealistic deadline.
What do you do when a dependency on another team slips?$q$, now()),
    ('01a0c450-6c10-7dc4-b732-ae372441cacb', 'BEHAVIORAL', 'HARD', $q$Leading Through Ambiguity$q$, $q$Describe a situation where the goal or requirements were unclear and you had to drive the
work forward anyway. How did you create clarity for yourself and others?$q$, $q$Explain what exactly was ambiguous.
How did you decide what to do first with incomplete information?
How did you bring others along?$q$, $q$Breaks ambiguity into concrete questions and assumptions
Makes reversible decisions quickly and flags irreversible ones
Aligns stakeholders (written proposals, check-ins)
Demonstrates ownership beyond their own tasks
Measurable outcome and reflection$q$, $q$Which assumption turned out wrong?
How did you decide when you had enough information?
How would you onboard a new teammate into that project?$q$, now()),
    ('01a0c450-6c11-72f0-9905-b8c2bcdd41a1', 'BEHAVIORAL', 'HARD', $q$A Decision You Got Wrong$q$, $q$Tell me about a significant decision you made that turned out to be wrong. How did you
discover it, and what did you do next?$q$, $q$Pick a decision with real consequences.
Explain your reasoning at the time — was it reasonable given what you knew?
Focus on recovery and what you changed.$q$, $q$Genuine mistake with meaningful impact (not a humble-brag)
Explains original reasoning honestly
Detected and communicated the problem quickly
Led the recovery / mitigation
Lasting change in behaviour or process$q$, $q$What signals did you ignore?
How did your team react?
How do you make similar decisions today?$q$, now()),
    ('01a0c450-6c12-75ec-a8c0-871196c42e11', 'SQL', 'EASY', $q$Top Customers by Revenue$q$, $q$Tables:
  customers(id, name, country)
  orders(id, customer_id, amount, created_at)

Return the 5 customers with the highest total order amount in 2025, with their total.
Customers with no orders should not appear.$q$, $q$Filter orders by date before aggregating.
GROUP BY the customer and SUM the amount.
ORDER BY the total descending and LIMIT 5.$q$, $q$Correct JOIN and GROUP BY
Date filter uses a half-open range (>= '2025-01-01' and < '2026-01-01')
Discusses ties for 5th place
Mentions an index that would help$q$, $q$Include customers with zero orders with a total of 0.
Top 5 per country instead of overall.
How would you handle ties so that all tied customers are returned?$q$, now()),
    ('01a0c450-6c13-73e8-8fd7-66de060aa9ab', 'SQL', 'EASY', $q$Find Duplicate Emails$q$, $q$Table: users(id, email, created_at)

Emails should be unique but a bug allowed duplicates (case-insensitive). List every
duplicated email (lower-cased) and how many rows share it.$q$, $q$Normalise case before grouping.
Which clause filters groups (not rows)?
HAVING count(*) > 1.$q$, $q$Uses lower() (or citext) to compare case-insensitively
GROUP BY + HAVING used correctly
Understands WHERE vs HAVING$q$, $q$Delete duplicates, keeping the oldest row for each email.
Prevent this at the schema level going forward.
What if emails also differ by surrounding whitespace?$q$, now()),
    ('01a0c450-6c14-74e4-bb8e-7f6ffa8ff180', 'SQL', 'MEDIUM', $q$Top 3 Salaries per Department$q$, $q$Tables:
  employees(id, name, salary, department_id)
  departments(id, name)

For each department, return the employees whose salary is among the top three DISTINCT
salaries in that department.$q$, $q$A plain LIMIT applies to the whole result, not per group.
Window functions compute a rank within each partition.
Which rank function handles 'distinct salaries' — RANK, DENSE_RANK or ROW_NUMBER?$q$, $q$Uses a window function with PARTITION BY department
Chooses DENSE_RANK and explains the difference to RANK / ROW_NUMBER
Filters on the rank in an outer query / CTE (not directly in WHERE)
Handles departments with fewer than three employees$q$, $q$Solve it without window functions.
Return the department's median salary.
How does this query perform on 100M rows?$q$, now()),
    ('01a0c450-6c15-7113-b9d9-9bdad92c374c', 'SQL', 'MEDIUM', $q$Running Balance$q$, $q$Table: transactions(id, account_id, amount, created_at)
(amount is positive for deposits, negative for withdrawals)

For each transaction, return the account's running balance after that transaction,
ordered by account and time.$q$, $q$A self-join works but is O(n^2) per account.
SUM(...) OVER (PARTITION BY ... ORDER BY ...) is a running total.
What happens with two transactions at the exact same timestamp?$q$, $q$Uses a window SUM with the right partition and order
Adds a tie-breaker (id) for deterministic ordering
Knows the default window frame and when ROWS vs RANGE matters$q$, $q$Find the first moment each account's balance went negative.
Return the balance at the end of every day, including days with no transactions.
How would you keep a running balance materialised as data grows?$q$, now()),
    ('01a0c450-6c16-751f-84aa-1ed1f71a3eac', 'SQL', 'HARD', $q$Longest Login Streak$q$, $q$Table: logins(user_id, login_date)   -- may contain several rows per user per day

For each user, return the length of their longest streak of consecutive calendar days
with at least one login.$q$, $q$De-duplicate to one row per user per day first.
For consecutive days, login_date minus ROW_NUMBER() is constant — the 'gaps and islands' trick.
Group by that constant to get each island's length.$q$, $q$Removes duplicate days before numbering
Applies the gaps-and-islands technique and can explain why it works
Aggregates island lengths and takes the max per user
Handles users with a single login$q$, $q$Return the start and end date of each user's longest streak.
Allow one missed day without breaking the streak.
What is the current streak as of today for each user?$q$, now()),
    ('01a0c450-6c17-7dd0-9328-3632b826f561', 'SQL', 'HARD', $q$Signup Funnel Conversion$q$, $q$Table: events(user_id, event_name, created_at)
event_name is one of: 'visit', 'signup', 'activate', 'purchase'

Compute, for users whose first 'visit' happened in March 2025, how many reached each
funnel step IN ORDER (signup after visit, activate after signup, purchase after activate),
each within 7 days of the previous step.$q$, $q$Start from each user's first visit.
Each step depends on the timestamp of the previous step — think chained CTEs or LATERAL joins.
Use MIN(created_at) for the earliest qualifying event after the previous step.$q$, $q$Correctly anchors on the first visit in the window
Enforces ordering and the 7-day constraint at each step
Uses LEFT JOINs so drop-offs are counted, not lost
Produces counts (and ideally conversion percentages) per step$q$, $q$Break the funnel down by acquisition channel.
Median time between signup and purchase.
How would you make this dashboard query fast on billions of events?$q$, now()),
    ('01a0c450-6c18-79e1-8a2c-65b3b0c0508f', 'FRONTEND', 'EASY', $q$Implement debounce$q$, $q$Implement `debounce(fn, wait)` that returns a function which delays calling `fn` until
`wait` ms have passed since the last call. The latest arguments and `this` must be used.

Then use it for a search input that only fetches after the user stops typing for 300 ms.$q$, $q$You need to remember a timer between calls — a closure.
Every call clears the previous timer and schedules a new one.
Preserve `this` and the latest args with apply.$q$, $q$Correct closure-based implementation
Uses the latest arguments and correct `this` binding
Explains debounce vs throttle
In the search example, handles stale responses arriving out of order$q$, $q$Add a `leading` option that fires on the first call.
Add cancel() and flush() methods.
Implement it as a React hook without re-creating the timer every render.$q$, now()),
    ('01a0c450-6c19-7b1c-9c58-fce34f817f27', 'FRONTEND', 'EASY', $q$Accessible Modal Dialog$q$, $q$Build a reusable modal dialog component (framework of your choice). It should open from a
button, close on Escape and backdrop click, and be usable with a keyboard and screen reader.$q$, $q$What should happen to focus when the dialog opens and closes?
Which ARIA attributes identify the dialog and its title?
Keyboard users shouldn't tab out into the page behind the modal.$q$, $q$Moves focus into the dialog and restores it on close
role="dialog", aria-modal and aria-labelledby used correctly
Focus trap and Escape handling
Prevents background scroll
Mentions the native <dialog> element and its trade-offs$q$, $q$Support nested modals.
Animate open/close without breaking focus management.
How do you test the accessibility of this component?$q$, now()),
    ('01a0c450-6c1a-734c-8b23-5fbf34bbc761', 'FRONTEND', 'MEDIUM', $q$Autocomplete With Keyboard Navigation$q$, $q$Build an autocomplete input: as the user types, fetch suggestions from `/api/search?q=`,
show them in a list, and allow selecting with mouse or arrow keys + Enter.$q$, $q$Debounce requests and ignore responses for outdated queries.
Keep an 'active index' in state for arrow-key navigation.
Look up the ARIA combobox pattern.$q$, $q$Debouncing + race-condition handling (AbortController or request ids)
Keyboard navigation with wrap-around and Escape to close
ARIA combobox/listbox roles and aria-activedescendant
Loading, empty and error states
Caching repeated queries$q$, $q$Highlight the matched part of each suggestion.
Support multi-select with chips.
How would you make this work offline?$q$, now()),
    ('01a0c450-6c1b-78d8-957f-c7b0f8df103f', 'FRONTEND', 'MEDIUM', $q$Infinite Scroll Feed$q$, $q$Build a feed that loads 20 posts at a time from a cursor-paginated API
(`/api/posts?cursor=`) and loads more automatically when the user nears the bottom.$q$, $q$Scroll event listeners fire constantly — is there a better browser API?
IntersectionObserver on a sentinel element at the end of the list.
Guard against firing a second request while one is in flight.$q$, $q$Uses IntersectionObserver (or throttled scroll) correctly
Prevents duplicate/in-flight requests and handles the end of the feed
Loading and error states with retry
Discusses memory/performance as the list grows$q$, $q$Preserve scroll position when navigating back to the feed.
New posts arrive at the top while the user is reading — how do you show them?
Render 10,000 posts smoothly.$q$, now()),
    ('01a0c450-6c1c-725f-a438-b45ffca72ba2', 'FRONTEND', 'HARD', $q$Virtualized List$q$, $q$Implement a list component that renders 100,000 rows smoothly. Only the rows visible in
the viewport (plus a small buffer) should be in the DOM. Start with fixed-height rows.$q$, $q$Compute the visible index range from scrollTop and row height.
A tall spacer element keeps the scrollbar correct.
Translate the rendered slice to its correct offset.$q$, $q$Correct windowing math with an overscan buffer
Scroll container / spacer structure explained
Avoids layout thrashing (no measuring in the scroll handler loop)
Stable keys and minimal re-renders
Accessibility caveats (find-in-page, screen readers) mentioned$q$, $q$Support variable, unknown row heights.
Add sticky group headers.
Make it work as a 2D grid.$q$, now()),
    ('01a0c450-6c1d-7305-8499-bee8a753c12c', 'FRONTEND', 'HARD', $q$Build a Tiny State Store$q$, $q$Implement a minimal global state store: `createStore(initialState)` returning
`getState()`, `setState(updater)` and `subscribe(listener)`. Then write a React hook
`useStore(store, selector)` that re-renders a component only when its selected slice changes.$q$, $q$Subscribers are just a Set of callbacks.
The hook must compare the previous and next selected value.
React 18 provides useSyncExternalStore for exactly this.$q$, $q$Correct store with unsubscribe support
Selector-based hook that avoids unnecessary re-renders
Knows about tearing and uses useSyncExternalStore
Discusses equality functions (Object.is vs shallow)$q$, $q$Add middleware (e.g. logging, persistence).
Support derived / computed values efficiently.
How would you debug which component re-rendered and why?$q$, now());
