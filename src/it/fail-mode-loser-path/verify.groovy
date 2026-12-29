def log = new File(basedir, 'build.log').text
assert log.contains('t:banned:1 via t:other:1')
// wrapper brings it only through lib:1, which loses to lib:2
assert !log.contains('via t:wrapper:1')
