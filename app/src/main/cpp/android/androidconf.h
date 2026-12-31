/* NetHack 5.0 androidconf.h (Android port) */
/* Copyright (c) Kenneth Lorber, Bethesda, Maryland, 1990, 1991, 1992, 1993. */
/* NetHack may be freely redistributed.  See license for details. */

#ifdef ANDROID
#ifndef ANDROIDCONF_H
#define ANDROIDCONF_H

/*
 * Android platform configuration.
 *
 * Options that must be visible before config.h makes its early decisions
 * are supplied by CMake: ANDROID, NOTTYGRAPHICS, DEFAULT_WINDOW_SYS,
 * NOCRASHREPORT, ZLIB_COMP and SND_LIB_ANDSOUND.
 *
 * Keep only options that are consumed after global.h includes this header.
 */

/* Port identification used in version/help output. */
#define PORT_ID "Android"

/* Filesystem and user identity. */
/* If no hard links. */
#define NO_FILE_LINKS
/* Allow the game itself to recover an aborted game. */
#define SELF_RECOVER
/*
 * Allow paths to be specified for HACKDIR, LEVELDIR, SAVEDIR,
 * BONESDIR, DATADIR, SCOREDIR, LOCKDIR, CONFIGDIR and TROUBLEDIR.
 */
#define NOCWD_ASSUMPTIONS
/* Android has no Unix uid; report a non-root user. */
#define getuid() 1
/* Android apps do not switch Unix credentials; use direct file access. */
#define OS_HAS_NO_CREDENTIALS

/* Input routing. */
/* Route NetHack's blocking character input to the Android window port. */
#undef getchar
#define getchar nhgetch
#undef tgetch
#define tgetch nhgetch
/* We do not support the '!' command. */
#undef SHELL

/* Logging. */
#define DUMPLOG

/* Game features. */
#define DLB
#define TILES_IN_GLYPHMAP
#define EDIT_GETLIN
#define ANDROID_GRAPHICS

/* Sound. */
#define USER_SOUNDS
#define SND_SOUNDEFFECTS_AUTOMAP
#define SND_SPEECH

/* External programs are not available on Android. */
#undef MAIL
#undef DEF_PAGER
#undef DEF_MAILREADER

/* Runtime behavior. */
#define NO_SIGNAL
/* Write a recovery checkpoint after 10 seconds without input. */
#define IDLECHECKPOINT

#endif /* ANDROIDCONF_H */
#endif /* ANDROID */
