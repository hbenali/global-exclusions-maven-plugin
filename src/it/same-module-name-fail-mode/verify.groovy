def log = new File(basedir, 'build.log').text
// one line for each of the two modules
assert log.readLines().count { it.startsWith('[ERROR]   core: commons-logging:commons-logging:1.3.5 via commons-beanutils:commons-beanutils:1.11.0') } == 2
