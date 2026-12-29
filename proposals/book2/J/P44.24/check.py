"""Check the operator instructions offline. No service access or LIVE evidence."""
from pathlib import Path
import re

guide = (Path(__file__).resolve().parent / "tools/live/games-live.md").read_text(encoding="utf-8")
setup, *steps = re.split(r"^## (?=\d+\. )", guide, flags=re.M)
actions = [
    ("A-start-signed-in", "automatically"),
    ("A-play-uninterrupted", "interruption"),
    ("A-cloud-enabled", "Episode 1"),
    ("A-achievement-earned", "title page"),
    ("B-restore-offer", "separately authorized read"),
    ("B-two-stories", "exactly one question"),
    ("B-delete-confirmation", "Confirm once"),
    ("A-cloud-removed", "snapshot is absent"),
]
required = ["pending-live", "game entry", "Link the test app", "ops/play.toml", "Enable saved games",
            "exact IDs", "tester accounts", "same approved build"]
if any(item not in setup for item in required):
    raise ValueError("Check the console and two-phone prerequisites")
if len(steps) != len(actions) or guide.count(".png") != len(actions):
    raise ValueError("Require eight ordered steps and eight phone captures")
for number, (step, (proof, observation)) in enumerate(zip(steps, actions), 1):
    filename = f"{number:02}-{proof}.png"
    if not step.startswith(f"{number}. ") or observation not in step or f"`{filename}`" not in step:
        raise ValueError(f"Check the observation and capture for step {number}")
print("Checked setup and eight ordered phone capture instructions. LIVE remains pending.")
