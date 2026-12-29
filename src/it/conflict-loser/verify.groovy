def log = new File(basedir, 'build.log').text
// t:d only shows up once t:b is gone and shared:1 wins the version conflict
assert !log.contains('matched nothing')
assert log.contains('excluding t:d:1 via t:x:1 > t:y:1 > t:shared:1')
