def log = new File(basedir, 'build.log').text
assert log.contains("must start with 'globalExclusions.'")
