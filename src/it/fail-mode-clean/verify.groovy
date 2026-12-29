def log = new File(basedir, 'build.log').text
assert log.contains('matched nothing')
assert !log.contains('Banned dependencies found')
