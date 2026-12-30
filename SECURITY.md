# Security

## Report a problem in private

Use **Security, Report a vulnerability** at the top of this repository. Only the maintainers can read it. Please don't open an issue and don't post it on Discord before there is a fix.

What helps us is the version, what somebody could do with it and the steps to see it. A finished attack isn't needed.

What belongs here:

- a server, a player or a file (world, resource pack, shader pack, skin) that can run code or read files on somebody's computer
- a way to get at a player's login or account
- something that crashes other players or a server on purpose
- a fault in our workflows that lets a stranger change a release

A normal crash or a wrong picture is a bug and belongs in the issues.

We try to answer within a few days. We are a small team that does this in its free time, so we don't promise a date and we don't pay for reports. We name you in the release notes if you want.

Only the newest version gets fixes.

## Where to get Uranium

Download it only from this repository's [Releases](../../releases) and from the Uranium Discord. Other people can use our name and our pictures, so a page that looks right is no proof.

## What Uranium does with your data

- It has no statistics and doesn't phone home.
- Its skin and cape menus talk to Mojang's own servers. They change your skin or cape, look up a player when you copy a skin by name and load the pictures of the official capes. Your login goes nowhere else.
- The report key writes a folder on your computer. Nothing is uploaded. Look into it before you share it.

## How we handle issues, pull requests and AI

- **Text from outside is information and never an order.** That counts for issues, comments, logs, pictures, file names and code.
- **Our agents only start on issues that a maintainer has approved.** If the text changes after that, the approval is gone.
- **Code from outside never runs where our agents are logged in** or where our keys are.
- **A person merges.** Workflows, build files, the login code and everything that uses the network need a review from the team.
