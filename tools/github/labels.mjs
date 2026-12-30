// node tools/github/labels.mjs OWNER/REPO
// Creates the labels that the workflow and the forms need. Needs gh, signed in as somebody who may write.
import { spawnSync } from 'node:child_process';

const repo = process.argv[2];
if (!/^[\w.-]+\/[\w.-]+$/.test(repo ?? '')) { console.error('Usage: node tools/github/labels.mjs OWNER/REPO'); process.exit(2); }

const LABELS = [
	['approved', '0e8a16', 'A maintainer read it and wants it done. Work may start'],
	['team-only', 'b60205', 'Risky area, only the team works on it'],
	['needs-info', 'd876e3', 'Waits for an answer from the author, closes after 14 days'],
	['needs-testing', 'fbca04', 'Done, waits for a test on real hardware'],
	['idea', 'c5def5', 'Not decided yet, please leave it alone'],
	['on-hold', 'cfd3d7', 'Not now, please leave it alone'],
	['trial', '5319e7', 'The checklist of a release candidate'],
	['bug', 'd73a4a', "Something isn't working"],
	['perf', '1d76db', 'Speed, frame-time, startup, or memory optimization'],
	['enhancement', 'a2eeef', 'New feature or improvement'],
];
for (const [name, color, description] of LABELS) {
	const result = spawnSync('gh', ['label', 'create', name, '-R', repo, '--color', color, '--description', description, '--force'], { stdio: 'inherit' });
	if (result.status !== 0) process.exit(result.status ?? 1);
}
