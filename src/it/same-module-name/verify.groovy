def log = new File(basedir, 'build.log').text
// one line for each of the two modules
assert log.readLines().count { it.startsWith('[ERROR]   core declares commons-beanutils:commons-beanutils,') } == 2
