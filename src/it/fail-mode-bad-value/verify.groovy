def log = new File(basedir, 'build.log').text
assert log.contains('global-exclusions.fail is')
