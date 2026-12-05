# NetHack core branch workflow

The core submodule (`app/src/main/cpp/NetHack`) is shared by the English and
Chinese builds. This document describes the repositories and remotes it uses,
what each branch is for, and how to initialize, develop, sync, and submit pull
requests to the Chinese upstream. See the [README](../README.md) for building
and running the app.

## 1. Repositories and remotes

```
NetHack/NetHack (English upstream)       remote: upstream
    │ fork
    ▼
yywSpace/NetHack (English fork)          remote: origin     ← the Android project's submodule
    ├── NetHack-5.0          English mirror
    ├── NetHack-5.0-and      English + Android integration
    └── NetHack-5.0-and-cn   Chinese + Android integration (used by the Chinese build)

StackC00ki3/Nethack-cn (Chinese upstream) remote: cn        ← pull request target
    ▲ fork
    │
yywSpace/NetHack-cn (Chinese fork)        remote: cnfork    ← pull request source
    └── NetHack-5.0-cn       Chinese only (the only place translations are edited)
```

The submodule's `.gitmodules` points at `yywSpace/NetHack`, so **buildable
branches must live on `origin`**. The Chinese fork only stores
`NetHack-5.0-cn`, which exists to open pull requests against the Chinese
upstream.

## 2. Branch responsibilities

| Branch | Content | Tracks | Buildable |
|---|---|---|---|
| `NetHack-5.0` | English mirror | `upstream/NetHack-5.0` | no |
| `NetHack-5.0-and` | English + Android integration | `origin/NetHack-5.0-and` | yes |
| `NetHack-5.0-and-cn` | Chinese + Android integration | `origin/NetHack-5.0-and-cn` | yes |
| `NetHack-5.0-cn` | Chinese translation | `cnfork/NetHack-5.0-cn` | no (no Android integration) |

Rules:

- **Translations are committed only on `NetHack-5.0-cn`**, the branch used for
  pull requests.
- **The Android integration commit exists only on `NetHack-5.0-and` and
  `NetHack-5.0-and-cn`.**
- `NetHack-5.0-and-cn` should equal "the current CN history plus one Android
  integration commit". Do not edit the same translation on both branches.

## 3. Initializing a fresh checkout

```powershell
git clone --recurse-submodules <repository-url> ANetHack
cd ANetHack

# The submodule is on a detached HEAD; switch to a buildable branch first
git -C app/src/main/cpp/NetHack switch --recurse-submodules NetHack-5.0-and

# A fresh clone only has origin, so add the other remotes
git -C app/src/main/cpp/NetHack remote add upstream https://github.com/NetHack/NetHack.git
git -C app/src/main/cpp/NetHack remote add cnfork   https://github.com/yywSpace/NetHack-cn.git
git -C app/src/main/cpp/NetHack fetch upstream cnfork

# Create the local Chinese branch the first time
git -C app/src/main/cpp/NetHack switch -c NetHack-5.0-cn cnfork/NetHack-5.0-cn
```

Notes:

- `clone` checks out the default branch only, but commits of every branch are
  downloaded into `.git`.
- `fetch` updates refs and objects in `.git` and **leaves the working tree
  untouched**; `checkout`/`switch` is what writes files.
- The submodule starts on a detached HEAD. Switch to a branch before editing,
  otherwise new commits are easy to lose.

## 4. Day-to-day development

### 4.1 English or Android integration

```powershell
git -C app/src/main/cpp/NetHack switch --recurse-submodules NetHack-5.0-and
# edit, build, then commit
git -C app/src/main/cpp/NetHack commit -am "..."
git -C app/src/main/cpp/NetHack push origin NetHack-5.0-and
```

### 4.2 Chinese text (for a pull request)

```powershell
git -C app/src/main/cpp/NetHack fetch cnfork
git -C app/src/main/cpp/NetHack switch --recurse-submodules NetHack-5.0-cn
git -C app/src/main/cpp/NetHack pull --ff-only cnfork NetHack-5.0-cn
# edit, then commit
git -C app/src/main/cpp/NetHack commit -am "..."
git -C app/src/main/cpp/NetHack push cnfork NetHack-5.0-cn
```

### 4.3 Building the Chinese version

`NetHack-5.0-cn` has no Android integration and will not build. Sync the change
to `NetHack-5.0-and-cn` first (see 5.3), then build.

## 5. Syncing

### 5.1 English upstream into `NetHack-5.0-and`

```powershell
git -C app/src/main/cpp/NetHack fetch upstream
git -C app/src/main/cpp/NetHack switch --recurse-submodules NetHack-5.0-and
git -C app/src/main/cpp/NetHack rebase upstream/NetHack-5.0
git -C app/src/main/cpp/NetHack push --force-with-lease origin NetHack-5.0-and
```

### 5.2 Chinese upstream into `NetHack-5.0-cn`

```powershell
git -C app/src/main/cpp/NetHack fetch cn
git -C app/src/main/cpp/NetHack switch --recurse-submodules NetHack-5.0-cn
git -C app/src/main/cpp/NetHack merge cn/Nethack-CN-5.0.0
git -C app/src/main/cpp/NetHack push cnfork NetHack-5.0-cn
```

### 5.3 `NetHack-5.0-cn` into `NetHack-5.0-and-cn`

Replay the Android integration commit onto the current CN history. If
`NetHack-5.0-and-cn` has accumulated duplicate translation commits, rebuild it
as "CN plus one Android integration commit" first:

```powershell
git -C app/src/main/cpp/NetHack switch NetHack-5.0-cn
git -C app/src/main/cpp/NetHack branch -f NetHack-5.0-and-cn NetHack-5.0-cn
git -C app/src/main/cpp/NetHack switch --recurse-submodules NetHack-5.0-and-cn
git -C app/src/main/cpp/NetHack cherry-pick <Android integration commit>
git -C app/src/main/cpp/NetHack push --force-with-lease origin NetHack-5.0-and-cn
```

For routine incremental syncs, rebasing works as well:

```powershell
git -C app/src/main/cpp/NetHack switch --recurse-submodules NetHack-5.0-and-cn
git -C app/src/main/cpp/NetHack rebase cn/Nethack-CN-5.0.0
```

### 5.4 `NetHack-5.0-and-cn` into `NetHack-5.0-cn` (reverse)

When a translation was edited on the build branch, move only the translation
commit back to CN. **Never include the Android integration commit.**

```powershell
git -C app/src/main/cpp/NetHack log --oneline NetHack-5.0-cn..NetHack-5.0-and-cn
git -C app/src/main/cpp/NetHack switch --recurse-submodules NetHack-5.0-cn
git -C app/src/main/cpp/NetHack cherry-pick -x <translation commit>
git -C app/src/main/cpp/NetHack push cnfork NetHack-5.0-cn
```

`git cherry -v NetHack-5.0-cn NetHack-5.0-and-cn` shows which commits already
exist as equivalent patches (a leading `-`) so empty cherry-picks can be
avoided.

## 6. Pull request to the Chinese upstream

```powershell
git -C app/src/main/cpp/NetHack push cnfork NetHack-5.0-cn
```

Then open:

```text
https://github.com/StackC00ki3/Nethack-cn/compare/Nethack-CN-5.0.0...yywSpace:NetHack-cn:NetHack-5.0-cn?expand=1
```

- base: `StackC00ki3/Nethack-cn`, branch `Nethack-CN-5.0.0`
- head: `yywSpace/NetHack-cn`, branch `NetHack-5.0-cn`
- The pull request should contain translation commits only. If an Android
  integration commit appears, the wrong branch was pushed.

### If pull requests are not needed

The `cnfork` fork exists only because GitHub requires a pull request's head
repository to be in the same fork network as its base. If changes are never
submitted to the Chinese upstream:

- keep `NetHack-5.0-cn` on `origin`, next to the other branches, and drop
  `cnfork` (both the remote and the fork repository);
- Chinese upstream updates are still fetched from the `cn` remote;
- this section does not apply, and sections 1 and 3 can ignore `cnfork`.

## 7. Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| `M submodules/pdcursesmod` | The nested submodule was not updated on branch switch | Use `--recurse-submodules`, or `git submodule update --init --recursive` |
| A commit cannot be found | It was made on a detached HEAD | `switch` to a branch before editing |
| `NetHack-5.0-cn` does not build | No Android integration, by design | Use `NetHack-5.0-and-cn` |
| Parent repository shows a submodule change | The submodule branch was switched | Expected; decide which branch the parent should record before committing |
