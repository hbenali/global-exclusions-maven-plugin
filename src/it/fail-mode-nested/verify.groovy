def log = new File(basedir, 'build.log').text
assert log.contains('t:bad1:1 via t:top:1')
assert log.contains('t:bad2:1 via t:top:1 > t:bad1:1')
