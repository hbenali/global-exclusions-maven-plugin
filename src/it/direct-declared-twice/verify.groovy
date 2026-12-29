def log = new File(basedir, 'build.log').text
def message = log.substring(log.indexOf('[ERROR]'))
def lines = message.readLines().findAll { it.contains('direct-declared-twice declares commons-beanutils:commons-beanutils') }
assert !lines.isEmpty()
assert lines.size() == lines.toSet().size()
