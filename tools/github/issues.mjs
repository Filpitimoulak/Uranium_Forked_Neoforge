// The helper behind .github/workflows/issues.yml, and the only way our agents pick work.
//
//   node tools/github/issues.mjs event          called by the workflow: /claim, /unclaim, guard of "approved", daily tidy-up
//   node tools/github/issues.mjs ready          prints the issues that are safe to start on, as JSON
//   node tools/github/issues.mjs ready 123      the same for one issue, with its text
//
// GH_TOKEN is the token and GITHUB_REPOSITORY is OWNER/REPO.
// Everything that people wrote is only ever data here. Nothing of it is run or put into a command.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

export const APPROVED = 'approved', TEAM_ONLY = 'team-only', NEEDS_INFO = 'needs-info';
const PARKED = ['idea', 'on-hold'];
const DAY = 86_400_000, CLAIM_DAYS = 5, INFO_DAYS = 14, MOST_CLAIMS = 3;
const HERE = path.dirname(fileURLToPath(import.meta.url));

// ---- What is decided, without any network, so that it can be tested ----

/** The numbers in trusted.txt. A line in any other form counts for nothing. */
export function trustedIds(text) {
	return new Set(text.split(/\r?\n/).map(line => /^(\d+)\s+[\w-]+\s*(#.*)?$/.exec(line.trim())?.[1]).filter(Boolean).map(Number));
}

/** "claim", "unclaim" or null. Only a first line that holds nothing else counts. */
export function command(body) {
	const first = (body ?? '').split(/\r?\n/)[0].trim().replace(/^Agent:\s*/, '');
	return first === '/claim' ? 'claim' : first === '/unclaim' ? 'unclaim' : null;
}

/**
 * Whether an issue may be worked on. `issue` is what `ISSUE` asks for.
 * The approval counts only if somebody from the list gave it, and only for the text as it was then.
 */
export function approval(issue, trusted) {
	const no = why => ({ ok: false, why });
	const labels = issue.labels.nodes.map(label => label.name);
	if (issue.state !== 'OPEN') return no('closed');
	if (!labels.includes(APPROVED)) return no('not approved');
	const given = issue.timelineItems.nodes.filter(item => item.__typename === 'LabeledEvent' && item.label.name === APPROVED).at(-1);
	if (!given) return no('nobody can be found who approved it');
	if (!trusted.has(given.actor?.databaseId)) return no('approved by somebody who is not on the list');
	const at = Date.parse(given.createdAt);
	if (issue.lastEditedAt && Date.parse(issue.lastEditedAt) >= at) return no('text changed after the approval');
	if (issue.timelineItems.nodes.some(item => item.__typename === 'RenamedTitleEvent' && Date.parse(item.createdAt) >= at)) return no('title changed after the approval');
	return { ok: true, by: given.actor.login, at: given.createdAt };
}

/** Why somebody can't claim an issue, or null if they can. */
export function claimProblem({ approved, labels, assignees, login, isTeam, held }) {
	if (assignees.includes(login)) return 'It is yours already.';
	if (assignees.length) return 'Somebody else is working on this one. Please pick another.';
	if (!approved.ok) return `This issue can't be claimed yet (${approved.why}). A maintainer has to approve it first.`;
	if (labels.some(label => PARKED.includes(label))) return 'This one is parked. Please pick another.';
	if (labels.includes(TEAM_ONLY) && !isTeam) return 'This one touches something risky, so only the team works on it.';
	if (!isTeam && held >= MOST_CLAIMS) return `You hold ${held} issues already. Finish one or give it back with \`/unclaim\`.`;
	return null;
}

/** What the daily run does with an issue: "release", "close", "answered" or null. */
export function daily(issue, now) {
	const items = issue.timelineItems.nodes;
	const labels = issue.labels.nodes.map(label => label.name);
	if (labels.includes(NEEDS_INFO)) {
		const asked = items.filter(item => item.__typename === 'LabeledEvent' && item.label.name === NEEDS_INFO).at(-1);
		if (asked) {
			const at = Date.parse(asked.createdAt);
			if (issue.comments.nodes.some(comment => comment.author?.login === issue.author?.login && Date.parse(comment.createdAt) > at)) return 'answered';
			if (now - at > INFO_DAYS * DAY) return 'close';
		}
	}
	const holders = issue.assignees.nodes.map(user => user.login);
	if (holders.length) {
		const taken = items.filter(item => item.__typename === 'AssignedEvent').at(-1);
		const working = items.some(item => item.__typename === 'CrossReferencedEvent' && item.source?.state === 'OPEN' && holders.includes(item.source.author?.login));
		if (taken && !working && now - Date.parse(taken.createdAt) > CLAIM_DAYS * DAY) return 'release';
	}
	return null;
}

/** What an agent gets to see. Text from people outside of the team is marked, and their comments are only counted. */
export function forAgents(issue, approved, trusted) {
	const team = issue.comments.nodes.filter(comment => trusted.has(comment.author?.databaseId));
	return {
		number: issue.number,
		url: issue.url,
		labels: issue.labels.nodes.map(label => label.name),
		assignees: issue.assignees.nodes.map(user => user.login),
		approvedBy: approved.by,
		approvedAt: approved.at,
		untrusted_title: issue.title,
		untrusted_text: issue.body,
		team_comments: team.map(comment => ({ by: comment.author.login, at: comment.createdAt, text: comment.body })),
		other_comments: issue.comments.totalCount - team.length
	};
}

// ---- GitHub ----

const ISSUE = `number url title body state lastEditedAt author { login }
	labels(first: 50) { nodes { name } }
	assignees(first: 10) { nodes { login } }
	comments(last: 100) { totalCount nodes { body createdAt author { login ... on User { databaseId } } } }
	timelineItems(last: 100, itemTypes: [LABELED_EVENT, RENAMED_TITLE_EVENT, ASSIGNED_EVENT, CROSS_REFERENCED_EVENT]) { nodes {
		__typename
		... on LabeledEvent { createdAt label { name } actor { login ... on User { databaseId } } }
		... on RenamedTitleEvent { createdAt }
		... on AssignedEvent { createdAt }
		... on CrossReferencedEvent { source { ... on PullRequest { state author { login } } } }
	} }`;

async function call(method, where, body) {
	const response = await fetch(`${process.env.GITHUB_API_URL ?? 'https://api.github.com'}${where}`, {
		method,
		headers: { Authorization: `Bearer ${process.env.GH_TOKEN}`, Accept: 'application/vnd.github+json', 'User-Agent': 'uranium-issues' },
		body: body && JSON.stringify(body)
	});
	if (!response.ok) throw new Error(`${method} ${where}: ${response.status}`);
	return response.status === 204 ? null : response.json();
}

async function query(text, variables) {
	const answer = await call('POST', '/graphql', { query: text, variables });
	if (answer.errors) throw new Error(answer.errors.map(error => error.message).join('; '));
	return answer.data;
}

const repository = () => {
	const [owner, name] = (process.env.GITHUB_REPOSITORY ?? '').split('/');
	if (!owner || !name) throw new Error('GITHUB_REPOSITORY must be OWNER/REPO');
	return { owner, name };
};

async function one(number) {
	return (await query(`query($owner: String!, $name: String!, $number: Int!) { repository(owner: $owner, name: $name) { issue(number: $number) { ${ISSUE} } } }`, { ...repository(), number })).repository.issue;
}

async function all(labels) {
	const found = [];
	for (let after = null; ;) {
		const page = (await query(`query($owner: String!, $name: String!, $after: String, $labels: [String!]) { repository(owner: $owner, name: $name) {
			issues(first: 25, after: $after, states: OPEN, labels: $labels, orderBy: { field: CREATED_AT, direction: ASC }) { pageInfo { hasNextPage endCursor } nodes { ${ISSUE} } } } }`, { ...repository(), after, labels })).repository.issues;
		found.push(...page.nodes);
		if (!page.pageInfo.hasNextPage) return found;
		after = page.pageInfo.endCursor;
	}
}

const base = number => { const { owner, name } = repository(); return `/repos/${owner}/${name}/issues/${number}`; };
const say = (number, body) => call('POST', `${base(number)}/comments`, { body });
const removeLabel = (number, label) => call('DELETE', `${base(number)}/labels/${encodeURIComponent(label)}`).catch(error => { if (!error.message.endsWith(' 404')) throw error; });

async function onEvent(event, trusted) {
	if (!event.issue) return everyDay();
	const number = event.issue.number, issue = await one(number);
	const labels = issue.labels.nodes.map(label => label.name);
	if (!event.comment) {
		const approved = approval(issue, trusted);
		if (issue.state === 'OPEN' && labels.includes(APPROVED) && !approved.ok) {
			await removeLabel(number, APPROVED);
			await say(number, `I took the \`${APPROVED}\` label off (${approved.why}). A maintainer has to read it again.`);
		}
		return;
	}
	const { login, id } = event.comment.user;
	if (event.action === 'created' && login === issue.author?.login && labels.includes(NEEDS_INFO)) await removeLabel(number, NEEDS_INFO);
	const wanted = command(event.comment.body);
	if (!wanted) return;
	const assignees = issue.assignees.nodes.map(user => user.login);
	if (wanted === 'unclaim') {
		if (!assignees.includes(login)) return;
		await call('DELETE', `${base(number)}/assignees`, { assignees: [login] });
		return say(number, 'Given back. Thanks for saying so.');
	}
	const { owner, name } = repository();
	const mine = await call('GET', `/repos/${owner}/${name}/issues?state=open&per_page=100&assignee=${encodeURIComponent(login)}`);
	const problem = claimProblem({ approved: approval(issue, trusted), labels, assignees, login, isTeam: trusted.has(id), held: mine.filter(item => !item.pull_request).length });
	if (problem) return say(number, problem);
	const answer = await call('POST', `${base(number)}/assignees`, { assignees: [login] });
	if (!answer.assignees.some(user => user.login === login)) return say(number, "GitHub didn't let me assign this to you. A maintainer has to do it.");
	return say(number, `It's yours, @${login}. Please open a draft pull request within ${CLAIM_DAYS} days.`);
}

async function everyDay() {
	for (const issue of await all(null)) {
		const what = daily(issue, Date.now());
		if (what === 'answered') await removeLabel(issue.number, NEEDS_INFO);
		if (what === 'close') {
			await say(issue.number, `There was no answer for ${INFO_DAYS} days, so I'm closing this. Write a comment if it still matters and we open it again.`);
			await call('PATCH', base(issue.number), { state: 'closed', state_reason: 'not_planned' });
		}
		if (what === 'release') {
			await call('DELETE', `${base(issue.number)}/assignees`, { assignees: issue.assignees.nodes.map(user => user.login) });
			await say(issue.number, `There is no open pull request after ${CLAIM_DAYS} days, so this issue is free again. Write \`/claim\` to take it back.`);
		}
	}
}

async function ready(number, trusted) {
	const issues = number ? [await one(number)] : await all([APPROVED]);
	const list = [];
	for (const issue of issues) {
		const approved = approval(issue, trusted);
		if (!approved.ok) { console.error(`#${issue.number}: ${approved.why}`); continue; }
		const seen = forAgents(issue, approved, trusted);
		if (!number && (seen.assignees.length || seen.labels.some(label => PARKED.includes(label)))) continue;
		if (!number) { delete seen.untrusted_text; delete seen.team_comments; }
		list.push(seen);
	}
	console.log(JSON.stringify(list, null, '\t'));
	if (number && !list.length) process.exitCode = 1;
}

if (process.argv[1] && import.meta.url === pathToFileURL(fs.realpathSync(process.argv[1])).href) {
	const trusted = trustedIds(fs.readFileSync(path.join(HERE, '..', '..', '.github', 'trusted.txt'), 'utf8'));
	const [what, number] = process.argv.slice(2);
	if (what === 'event') await onEvent(JSON.parse(fs.readFileSync(process.env.GITHUB_EVENT_PATH, 'utf8')), trusted);
	else if (what === 'ready' && (number === undefined || /^\d+$/.test(number))) await ready(number && Number(number), trusted);
	else { console.error('Usage: issues.mjs event | ready [number]'); process.exitCode = 2; }
}
