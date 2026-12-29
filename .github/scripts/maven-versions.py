#!/usr/bin/env python3
"""Prints, as JSON, the newest Apache Maven release of each minor line from 3.9 on.

A final release wins over its pre-releases; a line with none yet (4.0 today) gets its newest pre-release.
"""
import json
import re
import urllib.request

URL = "https://repo1.maven.org/maven2/org/apache/maven/apache-maven/maven-metadata.xml"
OLDEST = (3, 9)  # the pom's <prerequisites>
RANK = {"alpha": 0, "beta": 1, "rc": 2, None: 3}

with urllib.request.urlopen(URL, timeout=30) as response:
    metadata = response.read().decode()

newest = {}
for version in re.findall(r"<version>([^<]+)</version>", metadata):
    match = re.fullmatch(r"(\d+)\.(\d+)\.(\d+)(?:-(alpha|beta|rc)-(\d+))?", version)
    if not match:
        continue
    major, minor, patch, stage, number = match.groups()
    line = (int(major), int(minor))
    key = (int(patch), RANK[stage], int(number or 0))
    if line >= OLDEST and (line not in newest or key > newest[line][0]):
        newest[line] = (key, version)

if not newest:
    raise SystemExit("no Maven version found in " + URL)
print(json.dumps([newest[line][1] for line in sorted(newest)]))
