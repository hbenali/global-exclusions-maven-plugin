def log = new File(basedir, 'build.log').text
assert log.contains('the plugin takes no <configuration>')
