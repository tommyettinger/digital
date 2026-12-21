/*
 * Copyright (c) 2022-2023 See AUTHORS file.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 */

package com.github.tommyettinger.digital;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Provides ways to encode digits in different base systems, or radixes, and decode numbers written in those bases. This
 * includes base systems such as binary ({@link #BASE2}, using just 0 and 1), octal ({@link #BASE8}, 0 through 7),
 * decimal ({@link #BASE10}, 0 through 9), hexadecimal ({@link #BASE16}, 0-9 then A-F), and the even larger
 * hexatrigesimal ({@link #BASE36}, 0 through 9 then A-Z). Of special note are the three different approaches to
 * encoding base-64 data: {@link #BASE64} is the standard format, {@link #URI_SAFE} is the different format used when
 * encoding data for a URI (typically meant for the Internet), while {@link #SIMPLE64} is closer to the base-16 and
 * base-36 formats here, with "0" actually meaning 0 (which is not true for the other base-64 schemes). The newest Base
 * is @link #BASE86}, which is also the largest
 * base, and uses 0-9, A-Z, a-z, and then many punctuation characters. Even more bases can be created with
 * {@link #scrambledBase(Random)}, which when called creates a base-72 Base with randomized choices for digits;
 * this could be useful for obfuscating plain-text saved data so the average player can't read it.
 * <br>
 * Each of these base systems provides a way to write bytes, shorts, ints, and longs as variable-character-count signed
 * numbers or as fixed-character-count unsigned numbers, using {@link #signed(long)} and {@link #unsigned(long)}
 * respectively. There is only one reading method for each size of number, but it is capable of reading both the signed
 * and unsigned results, and never throws an Exception (it just returns 0 if no number could be read).
 * <br>
 * Each base system can also read and write floats and doubles in several ways. Regardless of what chars a Base normally
 * uses, all can print floats and doubles in the "normal" base-10 decimal format, such as 1234543.21, as well as using
 * scientific notation, such as 1.23454e+06. The methods {@link #decimal(float)} and {@link #scientific(float)} produce
 * those formats, while {@link #general(float)} changes between format based on the scale of its argument, and the new
 * {@link #friendly(float)} uses human-friendlier decimal notation for more inputs, switching to scientific only if the
 * result would be a very long piece of text. For decimal notation, you can optionally truncate and/or pad the output
 * with {@link #decimal(float, int)}.
 */
@SuppressWarnings({"ShiftOutOfRange", "PointlessBitwiseExpression"})
public class Base {
    /**
     * Binary, using the digits 0 and 1.
     */
    public static final Base BASE2 = new Base("01", true, '$', '+', '-');
    /**
     * Octal, using the digits 0-7.
     */
    public static final Base BASE8 = new Base("01234567", true, '$', '+', '-');
    /**
     * Decimal, using the digits 0-9.
     */
    public static final Base BASE10 = new Base("0123456789", true, '$', '+', '-');
    /**
     * Hexadecimal, using the digits 0-9 and then A-F (case-insensitive).
     */
    public static final Base BASE16 = new Base("0123456789ABCDEF", true, '$', '+', '-');
    /**
     * Hexatrigesimal, using the digits 0-9 and then A-Z (case-insensitive).
     */
    public static final Base BASE36 = new Base("0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ", true, '$', '+', '-');
    /**
     * One of three base-64 schemes available here, this is the more-standard one, using the digits A-Z, then a-z, then
     * 0-9, then + and / (case-sensitive). This uses * in place of + to indicate a positive sign, and - for negative.
     * Because this can use the / character, it sometimes needs quoting when used with libGDX's "minimal JSON" format.
     */
    public static final Base BASE64 = new Base("ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/", false, '=', '*', '-');
    /**
     * One of three base-64 schemes available here, this is meant for URI-encoding, using the digits A-Z, then a-z, then
     * 0-9, then + and - (case-sensitive). This uses * in place of + to indicate a positive sign, and ! in place of - .
     */
    public static final Base URI_SAFE = new Base("ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+-", false, '$', '*', '!');
    /**
     * One of three base-64 schemes available here, this is a non-standard one that is more in-line with common
     * expectations for how numbers should look. It uses the digits 0-9, then A-Z, then a-z, then ! and ? (all
     * case-sensitive). Unlike the other base-64 schemes, this uses + for its positive sign and - for its negative sign.
     */
    public static final Base SIMPLE64 = new Base("0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz!?", false, '$', '+', '-');
    /**
     * The second-largest base here, this uses digits 0-9 first, then A-Z, then a-z, then many punctuation characters:
     * <code>'/!@#$%^&amp;*()[]{}&lt;&gt;:?;|_=</code> . This uses + to indicate a positive sign, and - for negative.
     * This can encode a 32-bit number with 5 chars (unsigned); only {@link #BASE90} is also able to do this. As a
     * drawback, if a BASE86 encoded number is stored in libGDX's "minimal JSON" format, it will often need quoting,
     * which of the other bases, only {@link #BASE64} and {@link #BASE90} require sometimes.
     */
    public static final Base BASE86 = new Base("0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz'/!@#$%^&*()[]{}<>:?;|_=", false, ',', '+', '-');
    /**
     * The largest base here, this uses all ASCII characters from {@code %} to {@code ~} inclusive, with {@code #}
     * indicating positive and {@code !} indicating negative. Notably, it doesn't use the double quote or the dollar
     * sign, so it has slightly less trouble with escape sequences in Kotlin that use dollar signs to interpolate, but
     * it does use backslash as a normal digit. The reason this exists and uses the unusual order it does is so code can
     * directly get the value of a char between {@code %} to {@code ~} inclusive by simply subtracting {@code '%'} (or
     * 37) from the char; if the result is not in the 0-89 range (both inclusive), it isn't a valid digit.
     * Like {@link #BASE86} and unlike any other Bases here, this can encode a 32-bit number with 5 chars (unsigned). As
     * a drawback, if a BASE90 encoded number is stored in libGDX's "minimal JSON" format, it will often need quoting,
     * which of the other bases, only {@link #BASE64} and {@link #BASE86} require sometimes.
     */
    public static final Base BASE90 = new Base("%&'()*+,-./0123456789:;<=>?@ABCDEFGHIJKLMNOPQRSTUVWXYZ[\\]^_`abcdefghijklmnopqrstuvwxyz{|}~", false, '$', '#', '!');

    /**
     * All Base instances this knows about from its own constants.
     * We use Arrays.asList() here to ensure the returned List is immutable.
     */
    private static final List<Base> BASES = Arrays.asList(BASE2, BASE8, BASE10, BASE16, BASE36, BASE64, URI_SAFE, SIMPLE64, BASE86, BASE90);

    /**
     * Returns an immutable List of the Base instances this knows about from the start. Mostly useful for testing.
     * This is something like an enum's values() method, but unlike an enum, this returns the same, immutable List every
     * time it is called.
     *
     * @return an immutable List of all Base instances this knows about from the start
     */
    public static List<Base> values() {
        return BASES;
    }

    /**
     * The digits this will encode to, in order from smallest to largest. These are usually all in the ASCII range,
     * but if you call {@link #produceScrambledUnicode(Random)}, the output will be changed to (barely) randomized
     * characters from the Unified Canadian Aboriginal Syllabics block of Unicode, which isn't the best way to conceal
     * their meaning but at least it harder to confuse scrambled-base output with ASCII text, such as characters used
     * for XML or JSON syntax.
     * <br>
     * This should not be changed after the Base has been used; changing this makes a Base incompatible with its
     * previously-returned numbers as Strings.
     */
    public final char[] toEncoded;
    /**
     * An array of the digit values corresponding to different ASCII codepoints, with -1 used for codepoints that do
     * not correspond to any digit in this base.
     * <br>
     * This should not be changed after the Base has been used; changing this makes a Base incompatible with its
     * previously-returned numbers as Strings. You can change it in conjunction with {@link #toEncoded} as part of
     * creating a different Base, but if you are doing that to obfuscate output, you can use
     * {@link #scrambledBase(Random)} instead.
     */
    public final int[] fromEncoded;

    /**
     * When an encoding needs to indicate that a char is not considered part of a number, it uses this padding char;
     * this is mostly relevant for other code using Base-64 and URI-safe encodings, and is not used here. It
     * defaults to the space char, {@code ' '}, if not specified.
     */
    public final char paddingChar;
    /**
     * Can be used to indicate positive numbers; like {@code +} in most numeral systems, this is usually ignored.
     */
    public final char positiveSign;
    /**
     * Used to indicate negative numbers with {@link #signed(int)} and when reading them back with
     * {@link #readInt(CharSequence)}; like {@code -} in most numeral systems.
     */
    public final char negativeSign;
    /**
     * Will be true if this base system treats upper- and lower-case letters present in the encoding as the same.
     */
    public final boolean caseInsensitive;
    /**
     * What base or radix this uses; if you use {@link #unsigned(int)}, then base must be an even number.
     */
    public final int base;
    /**
     * Internal; stored lengths of the most common number sizes in this base.
     */
    private final int length1Byte, length2Byte, length4Byte, length8Byte;
    /**
     * Internal; used for temporary buffer space.
     */
    private transient final StringBuilder progress;

    /**
     * Constructs a Base with the given digits, ordered from smallest to largest, with any letters in the digits treated
     * as case-insensitive, and the normal sign characters '+' and '-'. All digits must be unique when compared as
     * case-insensitive; this means you can't have 'a' and 'A' both in the digits String, or any other repeats. You also
     * can't use '$', '+', or '-' in digits, and all chars in it should usually be ASCII. In many cases, Unicode
     * numbering systems outside of ASCII, but within a block of 128 or fewer chars may work, but this isn't assured.
     *
     * @param digits a String with two or more ASCII characters, all unique; none can be '$', '+', or '-'
     */
    public Base(String digits) {
        this(digits, true, '$', '+', '-');
    }

    /**
     * Constructs a base with the given digits, ordered from smallest to largest, specified treatment for case, and
     * specified padding char (currently unused other than to provide a separator), positive sign, and negative sign.
     * All digits must be unique, and if caseInsensitive is true, must also be unique when compared as
     * case-insensitive; this means that if caseInsensitive is true, you can't have 'a' and 'A' both in the digits
     * String, and you can never have any repeats. You also can't use padding, positiveSign, or negativeSign in digits,
     * and all chars in it should usually be ASCII. In many cases, Unicode numbering systems outside of ASCII, but
     * within a block of 128 or fewer chars may work, but this isn't assured.
     *
     * @param digits          a String or other CharSequence with two or more ASCII characters, all unique; none can be the same as the later sign parameters
     * @param caseInsensitive if true, digits will be converted to upper-case before any operations on them.
     * @param padding         only used to guarantee a separator is possible between numbers
     * @param positiveSign    typically '+'
     * @param negativeSign    typically '-'
     */
    public Base(CharSequence digits, boolean caseInsensitive, char padding, char positiveSign, char negativeSign) {
        paddingChar = padding;
        this.caseInsensitive = caseInsensitive;
        this.positiveSign = positiveSign;
        this.negativeSign = negativeSign;
        toEncoded = digits.toString().toCharArray();
        base = toEncoded.length;
        fromEncoded = new int[128];

        Arrays.fill(fromEncoded, -1);

        for (int i = 0; i < base; i++) {
            char to = toEncoded[i];
            fromEncoded[to & 127] = i;
            if (caseInsensitive)
                fromEncoded[Character.toLowerCase(to) & 127] = i;
        }
        double logBase = 1.0 / Math.log(base);
        length1Byte = (int) Math.ceil(Math.log(0x1p8) * logBase);
        length2Byte = (int) Math.ceil(Math.log(0x1p16) * logBase);
        length4Byte = (int) Math.ceil(Math.log(0x1p32) * logBase);
        length8Byte = (int) Math.ceil(Math.log(0x1p64) * logBase);
        progress = new StringBuilder(Math.max(length8Byte + 1, 32));
        progress.setLength(Math.max(length8Byte + 1, 32));
    }

    /**
     * An unlikely-to-be-used copy constructor. A Base doesn't have any changing state between method calls, so the only
     * reason you would need to copy an existing Base is to edit it. Even then, most changes would need to be made to
     * the contents of {@link #fromEncoded} and {@link #toEncoded}, since those can be edited, but other fields are
     * generally final here.
     *
     * @param other another Base; must be non-null
     */
    public Base(Base other) {
        paddingChar = other.paddingChar;
        caseInsensitive = other.caseInsensitive;
        positiveSign = other.positiveSign;
        negativeSign = other.negativeSign;
        base = other.base;
        toEncoded = Arrays.copyOf(other.toEncoded, base);
        fromEncoded = Arrays.copyOf(other.fromEncoded, 128);
        length1Byte = other.length1Byte;
        length2Byte = other.length2Byte;
        length4Byte = other.length4Byte;
        length8Byte = other.length8Byte;
        progress = new StringBuilder(Math.max(length8Byte + 1, 32));
        progress.setLength(Math.max(length8Byte + 1, 32));
    }

    /**
     * Returns a seemingly-gibberish Base that uses a radix of 72 and a randomly-ordered set of characters to represent
     * the different digit values. This is randomized by a Random generator, so if the parameter is seeded identically
     * (and is the same implementation), then an equivalent Base will be produced. This randomly chooses 72 digits from
     * a large set, <code>ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789?!@#$%^&amp;*-|=+</code>, and
     * sets the positive and negative signs to two different chars left over. The padding char is always space, ' '.
     *
     * @param random a Random used to shuffle the possible digits
     * @return a new Base with 72 random digits, as well as a random positive and negative sign
     */
    public static Base scrambledBase(Random random) {
        char[] options = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789?!@#$%^&*-|=+;".toCharArray();
        // Apply Fisher-Yates shuffle to the options.
        for (int i = options.length - 1; i > 0; i--) {
            int ii = random.nextInt(i + 1);
            char temp = options[i];
            options[i] = options[ii];
            options[ii] = temp;
        }

        // We can't use arbitrary pad and plus because alphanumeric characters are used for tags, and we need to allow
        // any alphanumeric characters for at least that purpose without also using alphanumeric chars as separators.
        // The negative sign can be arbitrary.
//        char pad = options[options.length - 3], plus = options[options.length - 2], minus = options[options.length - 1];
        char pad = '<', plus = '>', minus = options[options.length - 1];

        // The actual chars here don't matter, because they are replaced with the shuffled options.
        Base base = new Base("ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789?!@#$%^&*-", false, pad, plus, minus);
        System.arraycopy(options, 0, base.toEncoded, 0, 72);
        // Makes any digits that don't represent a number use the placeholder -1 value.
        Arrays.fill(base.fromEncoded, -1);

        for (int i = 0; i < base.base; i++) {
            // Makes from and to arrays match.
            base.fromEncoded[base.toEncoded[i] & 127] = i;
        }

        return base;
    }

    /**
     * Copies this Base and shuffles the digit values in the copy. Uses the given Random to perform the shuffle. This
     * can be useful to lightly obfuscate save files, or better, parts of save files, so that certain fields appear to
     * be one number but are actually a different one. If users don't know which entries use which scrambled Base, then
     * that could be a nice way to at least slow down unskilled tampering.
     *
     * @param random a Random used to shuffle the possible digits
     * @return a new Base that uses the same digits, but almost always with different values for those digits
     */
    public Base scramble(Random random) {
        Base base = new Base(this);
        Arrays.fill(base.fromEncoded, -1);

        // Apply Fisher-Yates shuffle to the options.
        for (int i = base.toEncoded.length - 1; i > 0; i--) {
            int ii = random.nextInt(i + 1);
            char temp = base.toEncoded[i];
            base.toEncoded[i] = base.toEncoded[ii];
            base.toEncoded[ii] = temp;
        }

        for (int i = 0; i < base.base; i++) {
            // Makes from and to arrays match.
            base.fromEncoded[base.toEncoded[i] & 127] = i;
        }
        return base;
    }

    /**
     * Changes the output characters of this Base to be selected from the Unified Canadian Aboriginal Syllabics block
     * of Unicode, which has 640 glyphs that the up-to-128 output chars a Base can have will be assigned to. Only the
     * lower 7 bits of each char are actually used, so the actual char chosen from the 640 possible only serves to
     * obfuscate the scrambled base a little, and to differentiate Base output from ASCII text, such as the characters
     * used for XML and JSON syntax. The {@link #paddingChar}, {@link #positiveSign}, and {@link #negativeSign} are not
     * changed at all.
     * @param random used to select which of 5 possible glyphs to use for each output char
     * @return a new Base that produces Unicode output, with only limited ASCII chars it can include
     */
    public Base produceScrambledUnicode(Random random) {
        Base base = new Base(this);
        for (int i = 0; i < base.toEncoded.length; i++) {
            base.toEncoded[i] ^= (char) (0x1400 + (random.nextInt(5) << 7));
        }
        return base;
    }

    /**
     * Stores this Base as a compact String; the String this produces is usually given to
     * {@link #deserializeFromString(CharSequence)} to restore the Base. Note that if you are using
     * {@link #scrambledBase(Random)}, you are also able to serialize the Random or its state, and that
     * can be used to produce a scrambled base again; this could be useful to conceal a scrambled base slightly.
     *
     * @return a String that can be given to {@link #deserializeFromString(CharSequence)} to obtain this Base again
     */
    public String serializeToString() {
        return String.valueOf(toEncoded) + (caseInsensitive ? '1' : '0') + paddingChar + positiveSign + negativeSign;
    }

    /**
     * Appends a compact textual form of this Base to the given StringBuilder, StringBuffer, CharBuffer, or similar.
     * You can read this back in using {@link #deserializeFromString(CharSequence)}.
     *
     * @param sb an Appendable CharSequence that will be modified
     * @return {@code sb}, after modifications, for chaining
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendSerialized(T sb) {
        try {
            for (int i = 0; i < toEncoded.length; i++) {
                sb.append(toEncoded[i]);
            }
            sb.append(caseInsensitive ? '1' : '0');
            sb.append(paddingChar);
            sb.append(positiveSign);
            sb.append(negativeSign);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        return sb;
    }

    /**
     * Given a String of a serialized Base (almost always produced by {@link #serializeToString()}), this re-creates
     * that Base and returns it.
     *
     * @param data a String that was almost always produced by {@link #serializeToString()}
     * @return the Base that {@code data} stores
     */
    public static Base deserializeFromString(CharSequence data) {
        int len;
        if ((len = data.length()) >= 5) {
            return new Base(data.subSequence(0, len - 4), data.charAt(len - 4) != '0', data.charAt(len - 3), data.charAt(len - 2), data.charAt(len - 1));
        }
        throw new IllegalArgumentException("The given data does not store a serialized Base.");
    }

    /**
     * Given a String of a serialized Base (generally produced by {@link #serializeToString()} or
     * {@link #appendSerialized(CharSequence)}) and the start (inclusive) and end (exclusive) indices to read from, this
     * re-creates that Base and returns it.
     *
     * @param data a String that was almost always produced by {@link #serializeToString()}
     * @param startIndex the first index (inclusive) to read from {@code data}
     * @param endIndex the last index (exclusive) to read from {@code data}; often the length of a String
     * @return the Base that {@code data} stores in the given section
     */
    public static Base deserializeFromString(CharSequence data, int startIndex, int endIndex) {
        if (startIndex >= 0 && endIndex > startIndex && endIndex - startIndex >= 5) {
            return new Base(data.subSequence(startIndex, endIndex - 4), data.charAt(endIndex - 4) != '0', data.charAt(endIndex - 3), data.charAt(endIndex - 2), data.charAt(endIndex - 1));
        }
        throw new IllegalArgumentException("The given data does not store a serialized Base.");
    }

    /**
     * Converts the given {@code number} to this Base as unsigned, returning a new String.
     * This always uses the same number of chars in any String it returns, as long as the Base is the same.
     *
     * @param number any long
     * @return a new String containing {@code number} in the radix this specifies.
     */
    public String unsigned(long number) {
        final int len = length8Byte - 1;
        final int halfBase = base >>> 1;
        for (int i = 0; i <= len; i++) {
            long quotient = (number >>> 1) / halfBase;
            progress.setCharAt(len - i, toEncoded[(int) (number - quotient * base)]);
            number = quotient;
        }
        return progress.substring(0, length8Byte);
    }

    /**
     * Converts the given {@code number} to this Base as unsigned, appending the result to
     * {@code builder}.
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any long
     * @return {@code builder}, with the encoded {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendUnsigned(T builder, long number) {
        final int len = length8Byte - 1;
        final int halfBase = base >>> 1;
        for (int i = 0; i <= len; i++) {
            long quotient = (number >>> 1) / halfBase;
            progress.setCharAt(len - i, toEncoded[(int) (number - quotient * base)]);
            number = quotient;
        }
        try {
            builder.append(progress, 0, length8Byte);
        } catch (IOException ignored) {
        }
        return builder;
    }

    /**
     * Converts the given {@code number} to this Base as signed, returning a new String.
     * This can vary in how many chars it uses, since it does not show leading zeroes and may use a {@code -} sign.
     *
     * @param number any long
     * @return a new String containing {@code number} in the radix this specifies.
     */
    public String signed(long number) {
        int run = length8Byte;
        final long sign = number >> -1;
        // number is made negative because 0x8000000000000000L and -(0x8000000000000000L) are both negative.
        // then modulus later will also return a negative number or 0, and we can negate that to get a good index.
        number = -(number + sign ^ sign);
        for (; ; run--) {
            progress.setCharAt(run, toEncoded[(int) -(number % base)]);
            if ((number /= base) == 0)
                break;
        }
        if (sign != 0) {
            progress.setCharAt(--run, negativeSign);
        }
        return progress.substring(run, length8Byte + 1);
    }

    /**
     * Converts the given {@code number} to this Base as signed, appending the result to
     * {@code builder}. This can vary in how many chars it uses, since it does not show leading zeroes and may use a
     * {@code -} sign.
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any long
     * @return {@code builder}, with the encoded {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendSigned(T builder, long number) {
        int run = length8Byte;
        final long sign = number >> -1;
        // number is made negative because 0x8000000000000000L and -(0x8000000000000000L) are both negative.
        // then modulus later will also return a negative number or 0, and we can negate that to get a good index.
        number = -(number + sign ^ sign);
        for (; ; run--) {
            progress.setCharAt(run, toEncoded[(int) -(number % base)]);
            if ((number /= base) == 0)
                break;
        }
        if (sign != 0) {
            progress.setCharAt(--run, negativeSign);
        }
        try {
            builder.append(progress, run, length8Byte + 1);
        } catch(IOException ignored){
        }
        return builder;
    }

    /**
     * Reads in a CharSequence containing only the digits present in this Base, with an optional sign at the
     * start, and returns the long they represent, or 0 if nothing could be read. The leading sign can be the
     * {@link #positiveSign} or {@link #negativeSign} if present; these are almost always '+' and '-'.
     * This can also represent negative numbers as they are printed by such methods as String.format
     * given a %x in the formatting string, or this class' {@link #unsigned(long)} method; that is, if the first
     * char of a max-length digit sequence is in the upper half of possible digits (such as 8 for hex digits or 4
     * for octal), then the whole number represents a negative number, using two's complement and so on. This means
     * when using base-16, "FFFFFFFFFFFFFFFF" would return the long -1 when passed to this, though you could also
     * simply use "-1". If you use both '-' at the start and have the most significant digit as 8 or higher, such as
     * with "-FFFFFFFFFFFFFFFF", then both indicate a negative number, but the digits will be processed first
     * (producing -1) and then the whole thing will be multiplied by -1 to flip the sign again (returning 1).
     * <br>
     * Should be fairly close to Java 8's Long.parseUnsignedLong method, which is an odd omission from earlier JDKs.
     * This doesn't throw on invalid input, though, instead returning 0 if the first char is not a valid digit, or
     * stopping the parse process early if an invalid digit is read before end is reached. If the parse is stopped
     * early, this behaves as you would expect for a number with fewer digits, and simply doesn't fill the larger places.
     *
     * @param cs a CharSequence, such as a String, containing only the digits in this Base and/or an optional initial sign (usually + or -)
     * @return the long that cs represents
     */
    public long readLong(final CharSequence cs) {
        return readLong(cs, 0, cs == null ? 0 : cs.length());
    }

    /**
     * Reads in a CharSequence containing only the digits present in this Base, with an optional sign at the
     * start, and returns the long they represent, or 0 if nothing could be read.  The leading sign can be the
     * {@link #positiveSign} or {@link #negativeSign} if present; these are almost always '+' and '-'.
     * This can also represent negative numbers as they are printed by such methods as String.format
     * given a %x in the formatting string, or this class' {@link #unsigned(long)} method; that is, if the first
     * char of a max-length digit sequence is in the upper half of possible digits (such as 8 for hex digits or 4
     * for octal), then the whole number represents a negative number, using two's complement and so on. This means
     * when using base-16, "FFFFFFFFFFFFFFFF" would return the long -1 when passed to this, though you could also
     * simply use "-1". If you use both '-' at the start and have the most significant digit as 8 or higher, such as
     * with "-FFFFFFFFFFFFFFFF", then both indicate a negative number, but the digits will be processed first
     * (producing -1) and then the whole thing will be multiplied by -1 to flip the sign again (returning 1).
     * <br>
     * Should be fairly close to Java 8's Long.parseUnsignedLong method, which is an odd omission from earlier JDKs.
     * This doesn't throw on invalid input, though, instead returning 0 if the first char is not a valid digit, or
     * stopping the parse process early if an invalid digit is read before end is reached. If the parse is stopped
     * early, this behaves as you would expect for a number with fewer digits, and simply doesn't fill the larger places.
     *
     * @param cs    a CharSequence, such as a String, containing only the digits in this Base and/or an optional initial sign (usually + or -)
     * @param start the (inclusive) first character position in cs to read
     * @param end   the (exclusive) last character position in cs to read (this after reading enough chars to represent the largest possible value)
     * @return the long that cs represents
     */
    public long readLong(final CharSequence cs, final int start, int end) {
        int len, h, lim;
        if (start < 0 || end <= 0 || end - start <= 0 || (len = cs.length()) - start <= 0 || end > len)
            return 0;
        char c = cs.charAt(start);
        if (c == negativeSign) {
            len = -1;
            h = 0;
            lim = length8Byte + 1;
        } else if (c == positiveSign) {
            len = 1;
            h = 0;
            lim = length8Byte + 1;
        } else if ((h = fromEncoded[c & 127]) < 0)
            return 0;
        else {
            len = 1;
            lim = length8Byte;
        }
        long data = h;
        for (int i = start + 1; i < end && i < start + lim; i++) {
            if ((h = fromEncoded[cs.charAt(i) & 127]) < 0)
                return data * len;
            data *= base;
            data += h;
        }
        return data * len;
    }

    /**
     * Reads in a char array containing only the digits present in this Base, with an optional sign at the
     * start, and returns the long they represent, or 0 if nothing could be read.  The leading sign can be the
     * {@link #positiveSign} or {@link #negativeSign} if present; these are almost always '+' and '-'.
     * This can also represent negative numbers as they are printed by such methods as String.format
     * given a %x in the formatting string, or this class' {@link #unsigned(long)} method; that is, if the first
     * char of a max-length digit sequence is in the upper half of possible digits (such as 8 for hex digits or 4
     * for octal), then the whole number represents a negative number, using two's complement and so on. This means
     * when using base-16, "FFFFFFFFFFFFFFFF" would return the long -1 when passed to this, though you could also
     * simply use "-1". If you use both '-' at the start and have the most significant digit as 8 or higher, such as
     * with "-FFFFFFFFFFFFFFFF", then both indicate a negative number, but the digits will be processed first
     * (producing -1) and then the whole thing will be multiplied by -1 to flip the sign again (returning 1).
     * <br>
     * Should be fairly close to Java 8's Long.parseUnsignedLong method, which is an odd omission from earlier JDKs.
     * This doesn't throw on invalid input, though, instead returning 0 if the first char is not a valid digit, or
     * stopping the parse process early if an invalid digit is read before end is reached. If the parse is stopped
     * early, this behaves as you would expect for a number with fewer digits, and simply doesn't fill the larger places.
     *
     * @param cs    a char array containing only the digits in this Base and/or an optional initial sign (usually + or -)
     * @param start the (inclusive) first character position in cs to read
     * @param end   the (exclusive) last character position in cs to read (this after reading enough chars to represent the largest possible value)
     * @return the long that cs represents
     */
    public long readLong(final char[] cs, final int start, int end) {
        int len, h, lim;
        if (start < 0 || end <= 0 || end - start <= 0 || cs == null || (len = cs.length) - start <= 0 || end > len)
            return 0;
        char c = cs[start];
        if (c == negativeSign) {
            len = -1;
            h = 0;
            lim = length8Byte + 1;
        } else if (c == positiveSign) {
            len = 1;
            h = 0;
            lim = length8Byte + 1;
        } else if ((h = fromEncoded[c & 127]) < 0)
            return 0;
        else {
            len = 1;
            lim = length8Byte;
        }
        long data = h;
        for (int i = start + 1; i < end && i < start + lim; i++) {
            if ((h = fromEncoded[cs[i] & 127]) < 0)
                return data * len;
            data *= base;
            data += h;
        }
        return data * len;
    }

    /**
     * Converts the given {@code number} to this Base as unsigned, returning a new String.
     * This always uses the same number of chars in any String it returns, as long as the Base is the same.
     *
     * @param number any int
     * @return a new String containing {@code number} in the radix this specifies.
     */
    public String unsigned(int number) {
        final int len = length4Byte - 1;
        final int halfBase = base >>> 1;
        for (int i = 0; i <= len; i++) {
            int quotient = (number >>> 1) / halfBase;
            progress.setCharAt(len - i, toEncoded[number - quotient * base | 0]); // | 0 is needed for GWT.
            number = quotient;
        }
        return progress.substring(0, length4Byte);
    }

    /**
     * Converts the given {@code number} to this Base as unsigned, appending the result to
     * {@code builder}.
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any int
     * @return {@code builder}, with the encoded {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendUnsigned(T builder, int number) {
        final int len = length4Byte - 1;
        final int halfBase = base >>> 1;
        for (int i = 0; i <= len; i++) {
            int quotient = (number >>> 1) / halfBase;
            progress.setCharAt(len - i, toEncoded[number - quotient * base | 0]); // | 0 is needed for GWT.
            number = quotient;
        }
        try {
            builder.append(progress, 0, length4Byte);
        } catch (IOException ignored) {
        }
        return builder;
    }

    /**
     * Converts the given {@code number} to this Base as signed, returning a new String.
     * This can vary in how many chars it uses, since it does not show leading zeroes and may use a {@code -} sign.
     *
     * @param number any int
     * @return a new String containing {@code number} in the radix this specifies.
     */
    public String signed(int number) {
        int run = length8Byte;
        final int sign = number >> -1;
        // number is made negative because 0x80000000 and -(0x80000000) are both negative.
        // then modulus later will also return a negative number or 0, and we can negate that to get a good index.
        number = -(number + sign ^ sign);
        for (; ; run--) {
            progress.setCharAt(run, toEncoded[-(number % base)]);
            if ((number /= base) == 0)
                break;
        }
        if (sign != 0) {
            progress.setCharAt(--run, negativeSign);
        }
        return progress.substring(run, length8Byte + 1);
    }

    /**
     * Converts the given {@code number} to this Base as signed, appending the result to
     * {@code builder}. This can vary in how many chars it uses, since it does not show leading zeroes and may use a
     * {@code -} sign.
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any int
     * @return {@code builder}, with the encoded {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendSigned(T builder, int number) {
        int run = length8Byte;
        final int sign = number >> -1;
        // number is made negative because 0x80000000 and -(0x80000000) are both negative.
        // then modulus later will also return a negative number or 0, and we can negate that to get a good index.
        number = -(number + sign ^ sign);
        for (; ; run--) {
            progress.setCharAt(run, toEncoded[-(number % base)]);
            if ((number /= base) == 0)
                break;
        }
        if (sign != 0) {
            progress.setCharAt(--run, negativeSign);
        }
        try {
            builder.append(progress, run, length8Byte + 1);
        } catch (IOException ignored) {
        }
        return builder;

    }

    /**
     * Reads in a CharSequence containing only the digits present in this Base, with an optional sign at the
     * start, and returns the int they represent, or 0 if nothing could be read.  The leading sign can be the
     * {@link #positiveSign} or {@link #negativeSign} if present; these are almost always '+' and '-'.
     * This can also represent negative numbers as they are printed by such methods as String.format
     * given a %x in the formatting string, or this class' {@link #unsigned(int)} method; that is, if the first
     * char of a max-length digit sequence is in the upper half of possible digits (such as 8 for hex digits or 4
     * for octal), then the whole number represents a negative number, using two's complement and so on. This means
     * when using base-16, "FFFFFFFF" would return the int -1 when passed to this, though you could also
     * simply use "-1". If you use both '-' at the start and have the most significant digit as 8 or higher, such as
     * with "-FFFFFFFF", then both indicate a negative number, but the digits will be processed first
     * (producing -1) and then the whole thing will be multiplied by -1 to flip the sign again (returning 1).
     * <br>
     * Should be fairly close to Java 8's Integer.parseUnsignedInt method, which is an odd omission from earlier
     * JDKs. This doesn't throw on invalid input, though, instead returning 0 if the first char is not a valid digit,
     * or stopping the parse process early if an invalid digit is read before end is reached. If the parse is stopped
     * early, this behaves as you would expect for a number with fewer digits, and simply doesn't fill the larger places.
     *
     * @param cs a CharSequence, such as a String, containing only the digits in this Base and/or an optional initial sign (usually + or -)
     * @return the int that cs represents
     */
    public int readInt(final CharSequence cs) {
        return readInt(cs, 0, cs == null ? 0 : cs.length());
    }

    /**
     * Reads in a CharSequence containing only the digits present in this Base, with an optional sign at the
     * start, and returns the int they represent, or 0 if nothing could be read.  The leading sign can be the
     * {@link #positiveSign} or {@link #negativeSign} if present; these are almost always '+' and '-'.
     * This can also represent negative numbers as they are printed by such methods as String.format
     * given a %x in the formatting string, or this class' {@link #unsigned(int)} method; that is, if the first
     * char of a max-length digit sequence is in the upper half of possible digits (such as 8 for hex digits or 4
     * for octal), then the whole number represents a negative number, using two's complement and so on. This means
     * when using base-16, "FFFFFFFF" would return the int -1 when passed to this, though you could also
     * simply use "-1". If you use both '-' at the start and have the most significant digit as 8 or higher, such as
     * with "-FFFFFFFF", then both indicate a negative number, but the digits will be processed first
     * (producing -1) and then the whole thing will be multiplied by -1 to flip the sign again (returning 1).
     * <br>
     * Should be fairly close to Java 8's Integer.parseUnsignedInt method, which is an odd omission from earlier JDKs.
     * This doesn't throw on invalid input, though, instead returning 0 if the first char is not a valid digit, or
     * stopping the parse process early if an invalid digit is read before end is reached. If the parse is stopped
     * early, this behaves as you would expect for a number with fewer digits, and simply doesn't fill the larger places.
     *
     * @param cs    a CharSequence, such as a String, containing only the digits in this Base and/or an optional initial sign (usually + or -)
     * @param start the (inclusive) first character position in cs to read
     * @param end   the (exclusive) last character position in cs to read (this after reading enough chars to represent the largest possible value)
     * @return the int that cs represents
     */
    public int readInt(final CharSequence cs, final int start, int end) {
        int len, h, lim;
        if (start < 0 || end <= 0 || end - start <= 0 || (len = cs.length()) - start <= 0 || end > len)
            return 0;
        char c = cs.charAt(start);
        if (c == negativeSign) {
            len = -1;
            h = 0;
            lim = length4Byte + 1;
        } else if (c == positiveSign) {
            len = 1;
            h = 0;
            lim = length4Byte + 1;
        } else if ((h = fromEncoded[c & 127]) < 0)
            return 0;
        else {
            len = 1;
            lim = length4Byte;
        }
        int data = h;
        for (int i = start + 1; i < end && i < start + lim; i++) {
            if ((h = fromEncoded[cs.charAt(i) & 127]) < 0)
                return data * len;
            data *= base;
            data += h;
        }
        return data * len;
    }

    /**
     * Reads in a char array containing only the digits present in this Base, with an optional sign at the
     * start, and returns the int they represent, or 0 if nothing could be read.  The leading sign can be the
     * {@link #positiveSign} or {@link #negativeSign} if present; these are almost always '+' and '-'.
     * This can also represent negative numbers as they are printed by such methods as String.format
     * given a %x in the formatting string, or this class' {@link #unsigned(int)} method; that is, if the first
     * char of a max-length digit sequence is in the upper half of possible digits (such as 8 for hex digits or 4
     * for octal), then the whole number represents a negative number, using two's complement and so on. This means
     * when using base-16, "FFFFFFFF" would return the int -1 when passed to this, though you could also
     * simply use "-1". If you use both '-' at the start and have the most significant digit as 8 or higher, such as
     * with "-FFFFFFFF", then both indicate a negative number, but the digits will be processed first
     * (producing -1) and then the whole thing will be multiplied by -1 to flip the sign again (returning 1).
     * <br>
     * Should be fairly close to Java 8's Integer.parseUnsignedInt method, which is an odd omission from earlier JDKs.
     * This doesn't throw on invalid input, though, instead returning 0 if the first char is not a valid digit, or
     * stopping the parse process early if an invalid digit is read before end is reached. If the parse is stopped
     * early, this behaves as you would expect for a number with fewer digits, and simply doesn't fill the larger places.
     *
     * @param cs    a char array containing only the digits in this Base and/or an optional initial sign (usually + or -)
     * @param start the (inclusive) first character position in cs to read
     * @param end   the (exclusive) last character position in cs to read (this after reading enough chars to represent the largest possible value)
     * @return the int that cs represents
     */
    public int readInt(final char[] cs, final int start, int end) {
        int len, h, lim;
        if (start < 0 || end <= 0 || end - start <= 0 || cs == null || (len = cs.length) - start <= 0 || end > len)
            return 0;
        char c = cs[start];
        if (c == negativeSign) {
            len = -1;
            h = 0;
            lim = length4Byte + 1;
        } else if (c == positiveSign) {
            len = 1;
            h = 0;
            lim = length4Byte + 1;
        } else if ((h = fromEncoded[c & 127]) < 0)
            return 0;
        else {
            len = 1;
            lim = length4Byte;
        }
        int data = h;
        for (int i = start + 1; i < end && i < start + lim; i++) {
            if ((h = fromEncoded[cs[i] & 127]) < 0)
                return data * len;
            data *= base;
            data += h;
        }
        return data * len;
    }

    /**
     * Converts the given {@code number} to this Base as unsigned, returning a new String.
     * This always uses the same number of chars in any String it returns, as long as the Base is the same.
     *
     * @param number any short
     * @return a new String containing {@code number} in the radix this specifies.
     */
    public String unsigned(short number) {
        final int len = length2Byte - 1;
        final int halfBase = base >>> 1;
        for (int i = 0; i <= len; i++) {
            int quotient = (((number & 0xFFFF) >>> 1) / halfBase);
            progress.setCharAt(len - i, toEncoded[(number & 0xFFFF) - quotient * base]);
            number = (short) quotient;
        }
        return progress.substring(0, length2Byte);
    }

    /**
     * Converts the given {@code number} to this Base as unsigned, appending the result to
     * {@code builder}.
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any short
     * @return {@code builder}, with the encoded {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendUnsigned(T builder, short number) {
        final int len = length2Byte - 1;
        final int halfBase = base >>> 1;
        for (int i = 0; i <= len; i++) {
            int quotient = (((number & 0xFFFF) >>> 1) / halfBase);
            progress.setCharAt(len - i, toEncoded[(number & 0xFFFF) - quotient * base]);
            number = (short) quotient;
        }
        try {
            builder.append(progress, 0, length2Byte);
        } catch (IOException ignored) {
        }
        return builder;
    }

    /**
     * Converts the given {@code number} to this Base as signed, returning a new String.
     * This can vary in how many chars it uses, since it does not show leading zeroes and may use a {@code -} sign.
     *
     * @param number any short
     * @return a new String containing {@code number} in the radix this specifies.
     */
    public String signed(short number) {
        int run = length8Byte;
        final int sign = number >> -1;
        // number is made negative because 0x80000000 and -(0x80000000) are both negative.
        // then modulus later will also return a negative number or 0, and we can negate that to get a good index.
        number = (short) -(number + sign ^ sign);
        for (; ; run--) {
            progress.setCharAt(run, toEncoded[-(number % base)]);
            if ((number /= base) == 0)
                break;
        }
        if (sign != 0) {
            progress.setCharAt(--run, negativeSign);
        }
        return progress.substring(run, length8Byte + 1);
    }

    /**
     * Converts the given {@code number} to this Base as signed, appending the result to
     * {@code builder}. This can vary in how many chars it uses, since it does not show leading zeroes and may use a
     * {@code -} sign.
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any short
     * @return {@code builder}, with the encoded {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendSigned(T builder, short number) {
        int run = length8Byte;
        final int sign = number >> -1;
        // number is made negative because 0x80000000 and -(0x80000000) are both negative.
        // then modulus later will also return a negative number or 0, and we can negate that to get a good index.
        number = (short) -(number + sign ^ sign);
        for (; ; run--) {
            progress.setCharAt(run, toEncoded[-(number % base)]);
            if ((number /= base) == 0)
                break;
        }
        if (sign != 0) {
            progress.setCharAt(--run, negativeSign);
        }
        try {
            builder.append(progress, run, length8Byte + 1);
        } catch (IOException ignored) {
        }
        return builder;

    }

    /**
     * Reads in a CharSequence containing only the digits present in this Base, with an optional sign at the
     * start, and returns the short they represent, or 0 if nothing could be read.  The leading sign can be the
     * {@link #positiveSign} or {@link #negativeSign} if present; these are almost always '+' and '-'.
     * This can also represent negative numbers as they are printed by such methods as String.format
     * given a %x in the formatting string, or this class' {@link #unsigned(short)} method; that is, if the first
     * char of a max-length digit sequence is in the upper half of possible digits (such as 8 for hex digits or 4
     * for octal), then the whole number represents a negative number, using two's complement and so on. This means
     * when using base-16, "FFFF" would return the short -1 when passed to this, though you could also
     * simply use "-1". If you use both '-' at the start and have the most significant digit as 8 or higher, such as
     * with "-FFFF", then both indicate a negative number, but the digits will be processed first
     * (producing -1) and then the whole thing will be multiplied by -1 to flip the sign again (returning 1).
     * <br>
     * Should be fairly close to Java 8's Integer.parseUnsignedInt method, which doesn't exist for shorts.
     * This doesn't throw on invalid input, though, instead returning 0 if the first char is not a valid digit, or
     * stopping the parse process early if an invalid digit is read before end is reached. If the parse is stopped
     * early, this behaves as you would expect for a number with fewer digits, and simply doesn't fill the larger places.
     *
     * @param cs a CharSequence, such as a String, containing only the digits in this Base and/or an optional initial sign (usually + or -)
     * @return the short that cs represents
     */
    public short readShort(final CharSequence cs) {
        return readShort(cs, 0, cs == null ? 0 : cs.length());
    }

    /**
     * Reads in a CharSequence containing only the digits present in this Base, with an optional sign at the
     * start, and returns the short they represent, or 0 if nothing could be read.  The leading sign can be the
     * {@link #positiveSign} or {@link #negativeSign} if present; these are almost always '+' and '-'.
     * This can also represent negative numbers as they are printed by such methods as String.format
     * given a %x in the formatting string, or this class' {@link #unsigned(short)} method; that is, if the first
     * char of a max-length digit sequence is in the upper half of possible digits (such as 8 for hex digits or 4
     * for octal), then the whole number represents a negative number, using two's complement and so on. This means
     * when using base-16, "FFFF" would return the short -1 when passed to this, though you could also
     * simply use "-1". If you use both '-' at the start and have the most significant digit as 8 or higher, such as
     * with "-FFFF", then both indicate a negative number, but the digits will be processed first
     * (producing -1) and then the whole thing will be multiplied by -1 to flip the sign again (returning 1).
     * <br>
     * Should be fairly close to Java 8's Integer.parseUnsignedInt method, which doesn't exist for shorts.
     * This doesn't throw on invalid input, though, instead returning 0 if the first char is not a valid digit, or
     * stopping the parse process early if an invalid digit is read before end is reached. If the parse is stopped
     * early, this behaves as you would expect for a number with fewer digits, and simply doesn't fill the larger places.
     *
     * @param cs    a CharSequence, such as a String, containing only the digits in this Base and/or an optional initial sign (usually + or -)
     * @param start the (inclusive) first character position in cs to read
     * @param end   the (exclusive) last character position in cs to read (this after reading enough chars to represent the largest possible value)
     * @return the short that cs represents
     */
    public short readShort(final CharSequence cs, final int start, int end) {
        int len, h, lim;
        if (start < 0 || end <= 0 || end - start <= 0 || (len = cs.length()) - start <= 0 || end > len)
            return 0;
        char c = cs.charAt(start);
        if (c == negativeSign) {
            len = -1;
            h = 0;
            lim = length2Byte + 1;
        } else if (c == positiveSign) {
            len = 1;
            h = 0;
            lim = length2Byte + 1;
        } else if ((h = fromEncoded[c & 127]) < 0)
            return 0;
        else {
            len = 1;
            lim = length2Byte;
        }
        short data = (short) h;
        for (int i = start + 1; i < end && i < start + lim; i++) {
            if ((h = fromEncoded[cs.charAt(i) & 127]) < 0)
                return (short) (data * len);
            data *= base;
            data += h;
        }
        return (short) (data * len);
    }

    /**
     * Reads in a char array containing only the digits present in this Base, with an optional sign at the
     * start, and returns the short they represent, or 0 if nothing could be read.  The leading sign can be the
     * {@link #positiveSign} or {@link #negativeSign} if present; these are almost always '+' and '-'.
     * This can also represent negative numbers as they are printed by such methods as String.format
     * given a %x in the formatting string, or this class' {@link #unsigned(short)} method; that is, if the first
     * char of a max-length digit sequence is in the upper half of possible digits (such as 8 for hex digits or 4
     * for octal), then the whole number represents a negative number, using two's complement and so on. This means
     * when using base-16, "FFFF" would return the short -1 when passed to this, though you could also
     * simply use "-1". If you use both '-' at the start and have the most significant digit as 8 or higher, such as
     * with "-FFFF", then both indicate a negative number, but the digits will be processed first
     * (producing -1) and then the whole thing will be multiplied by -1 to flip the sign again (returning 1).
     * <br>
     * Should be fairly close to Java 8's Integer.parseUnsignedInt method, which doesn't exist for shorts.
     * This doesn't throw on invalid input, though, instead returning 0 if the first char is not a valid digit, or
     * stopping the parse process early if an invalid digit is read before end is reached. If the parse is stopped
     * early, this behaves as you would expect for a number with fewer digits, and simply doesn't fill the larger places.
     *
     * @param cs    a char array containing only the digits in this Base and/or an optional initial sign (usually + or -)
     * @param start the (inclusive) first character position in cs to read
     * @param end   the (exclusive) last character position in cs to read (this after reading enough chars to represent the largest possible value)
     * @return the short that cs represents
     */
    public short readShort(final char[] cs, final int start, int end) {
        int len, h, lim;
        if (start < 0 || end <= 0 || end - start <= 0 || cs == null || (len = cs.length) - start <= 0 || end > len)
            return 0;
        char c = cs[start];
        if (c == negativeSign) {
            len = -1;
            h = 0;
            lim = length2Byte + 1;
        } else if (c == positiveSign) {
            len = 1;
            h = 0;
            lim = length2Byte + 1;
        } else if ((h = fromEncoded[c & 127]) < 0)
            return 0;
        else {
            len = 1;
            lim = length2Byte;
        }
        short data = (short) h;
        for (int i = start + 1; i < end && i < start + lim; i++) {
            if ((h = fromEncoded[cs[i] & 127]) < 0)
                return (short) (data * len);
            data *= base;
            data += h;
        }
        return (short) (data * len);
    }

    /**
     * Converts the given {@code number} to this Base as unsigned, returning a new String.
     * This always uses the same number of chars in any String it returns, as long as the Base is the same.
     *
     * @param number any byte
     * @return a new String containing {@code number} in the radix this specifies.
     */
    public String unsigned(byte number) {
        final int len = length1Byte - 1;
        final int halfBase = base >>> 1;
        for (int i = 0; i <= len; i++) {
            int quotient = (((number & 0xFF) >>> 1) / halfBase);
            progress.setCharAt(len - i, toEncoded[(number & 0xFF) - quotient * base]);
            number = (byte) quotient;
        }
        return progress.substring(0, length1Byte);
    }

    /**
     * Converts the given {@code number} to this Base as unsigned, appending the result to
     * {@code builder}.
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any byte
     * @return {@code builder}, with the encoded {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendUnsigned(T builder, byte number) {
        final int len = length1Byte - 1;
        final int halfBase = base >>> 1;
        for (int i = 0; i <= len; i++) {
            int quotient = (((number & 0xFF) >>> 1) / halfBase);
            progress.setCharAt(len - i, toEncoded[(number & 0xFF) - quotient * base]);
            number = (byte) quotient;
        }
        try {
            builder.append(progress, 0, length1Byte);
        } catch (IOException ignored) {
        }
        return builder;
    }

    /**
     * Converts the given {@code number} to this Base as signed, returning a new String.
     * This can vary in how many chars it uses, since it does not show leading zeroes and may use a {@code -} sign.
     *
     * @param number any byte
     * @return a new String containing {@code number} in the radix this specifies.
     */
    public String signed(byte number) {
        int run = length8Byte;
        final int sign = number >> -1;
        // number is made negative because 0x80000000 and -(0x80000000) are both negative.
        // then modulus later will also return a negative number or 0, and we can negate that to get a good index.
        number = (byte) -(number + sign ^ sign);
        for (; ; run--) {
            progress.setCharAt(run, toEncoded[-(number % base)]);
            if ((number /= base) == 0)
                break;
        }
        if (sign != 0) {
            progress.setCharAt(--run, negativeSign);
        }
        return progress.substring(run, length8Byte + 1);
    }

    /**
     * Converts the given {@code number} to this Base as signed, appending the result to
     * {@code builder}. This can vary in how many chars it uses, since it does not show leading zeroes and may use a
     * {@code -} sign.
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any byte
     * @return {@code builder}, with the encoded {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendSigned(T builder, byte number) {
        int run = length8Byte;
        final int sign = number >> -1;
        // number is made negative because 0x80000000 and -(0x80000000) are both negative.
        // then modulus later will also return a negative number or 0, and we can negate that to get a good index.
        number = (byte) -(number + sign ^ sign);
        for (; ; run--) {
            progress.setCharAt(run, toEncoded[-(number % base)]);
            if ((number /= base) == 0)
                break;
        }
        if (sign != 0) {
            progress.setCharAt(--run, negativeSign);
        }
        try {
            builder.append(progress, run, length8Byte + 1);
        } catch (IOException ignored) {
        }
        return builder;
    }

    /**
     * Reads in a CharSequence containing only the digits present in this Base, with an optional sign at the
     * start, and returns the byte they represent, or 0 if nothing could be read.  The leading sign can be the
     * {@link #positiveSign} or {@link #negativeSign} if present; these are almost always '+' and '-'.
     * This can also represent negative numbers as they are printed by such methods as String.format
     * given a %x in the formatting string, or this class' {@link #unsigned(byte)} method; that is, if the first
     * char of a max-length digit sequence is in the upper half of possible digits (such as 8 for hex digits or 4
     * for octal), then the whole number represents a negative number, using two's complement and so on. This means
     * when using base-16, "FF" would return the byte -1 when passed to this, though you could also
     * simply use "-1". If you use both '-' at the start and have the most significant digit as 8 or higher, such as
     * with "-FF", then both indicate a negative number, but the digits will be processed first
     * (producing -1) and then the whole thing will be multiplied by -1 to flip the sign again (returning 1).
     * <br>
     * Should be fairly close to Java 8's Integer.parseUnsignedInt method, which doesn't exist for bytes.
     * This doesn't throw on invalid input, though, instead returning 0 if the first char is not a valid digit, or
     * stopping the parse process early if an invalid digit is read before end is reached. If the parse is stopped
     * early, this behaves as you would expect for a number with fewer digits, and simply doesn't fill the larger places.
     *
     * @param cs a CharSequence, such as a String, containing only the digits in this Base and/or an optional initial sign (usually + or -)
     * @return the byte that cs represents
     */
    public byte readByte(final CharSequence cs) {
        return readByte(cs, 0, cs == null ? 0 : cs.length());
    }

    /**
     * Reads in a CharSequence containing only the digits present in this Base, with an optional sign at the
     * start, and returns the byte they represent, or 0 if nothing could be read.  The leading sign can be the
     * {@link #positiveSign} or {@link #negativeSign} if present; these are almost always '+' and '-'.
     * This can also represent negative numbers as they are printed by such methods as String.format
     * given a %x in the formatting string, or this class' {@link #unsigned(byte)} method; that is, if the first
     * char of a max-length digit sequence is in the upper half of possible digits (such as 8 for hex digits or 4
     * for octal), then the whole number represents a negative number, using two's complement and so on. This means
     * when using base-16, "FF" would return the byte -1 when passed to this, though you could also
     * simply use "-1". If you use both '-' at the start and have the most significant digit as 8 or higher, such as
     * with "-FF", then both indicate a negative number, but the digits will be processed first
     * (producing -1) and then the whole thing will be multiplied by -1 to flip the sign again (returning 1).
     * <br>
     * Should be fairly close to Java 8's Integer.parseUnsignedInt method, which doesn't exist for bytes.
     * This doesn't throw on invalid input, though, instead returning 0 if the first char is not a valid digit, or
     * stopping the parse process early if an invalid digit is read before end is reached. If the parse is stopped
     * early, this behaves as you would expect for a number with fewer digits, and simply doesn't fill the larger places.
     *
     * @param cs    a CharSequence, such as a String, containing only the digits in this Base and/or an optional initial sign (usually + or -)
     * @param start the (inclusive) first character position in cs to read
     * @param end   the (exclusive) last character position in cs to read (this after reading enough chars to represent the largest possible value)
     * @return the byte that cs represents
     */
    public byte readByte(final CharSequence cs, final int start, int end) {
        int len, h, lim;
        if (start < 0 || end <= 0 || end - start <= 0 || (len = cs.length()) - start <= 0 || end > len)
            return 0;
        char c = cs.charAt(start);
        if (c == negativeSign) {
            len = -1;
            h = 0;
            lim = length1Byte + 1;
        } else if (c == positiveSign) {
            len = 1;
            h = 0;
            lim = length1Byte + 1;
        } else if ((h = fromEncoded[c & 127]) < 0)
            return 0;
        else {
            len = 1;
            lim = length1Byte;
        }
        byte data = (byte) h;
        for (int i = start + 1; i < end && i < start + lim; i++) {
            if ((h = fromEncoded[cs.charAt(i) & 127]) < 0)
                return (byte) (data * len);
            data *= base;
            data += h;
        }
        return (byte) (data * len);
    }

    /**
     * Reads in a char array containing only the digits present in this Base, with an optional sign at the
     * start, and returns the byte they represent, or 0 if nothing could be read.  The leading sign can be the
     * {@link #positiveSign} or {@link #negativeSign} if present; these are almost always '+' and '-'.
     * This can also represent negative numbers as they are printed by such methods as String.format
     * given a %x in the formatting string, or this class' {@link #unsigned(byte)} method; that is, if the first
     * char of a max-length digit sequence is in the upper half of possible digits (such as 8 for hex digits or 4
     * for octal), then the whole number represents a negative number, using two's complement and so on. This means
     * when using base-16, "FF" would return the byte -1 when passed to this, though you could also
     * simply use "-1". If you use both '-' at the start and have the most significant digit as 8 or higher, such as
     * with "-FF", then both indicate a negative number, but the digits will be processed first
     * (producing -1) and then the whole thing will be multiplied by -1 to flip the sign again (returning 1).
     * <br>
     * Should be fairly close to Java 8's Integer.parseUnsignedInt method, which doesn't exist for bytes.
     * This doesn't throw on invalid input, though, instead returning 0 if the first char is not a valid digit, or
     * stopping the parse process early if an invalid digit is read before end is reached. If the parse is stopped
     * early, this behaves as you would expect for a number with fewer digits, and simply doesn't fill the larger places.
     *
     * @param cs    a char array containing only the digits in this Base and/or an optional initial sign (usually + or -)
     * @param start the (inclusive) first character position in cs to read
     * @param end   the (exclusive) last character position in cs to read (this after reading enough chars to represent the largest possible value)
     * @return the byte that cs represents
     */
    public byte readByte(final char[] cs, final int start, int end) {
        int len, h, lim;
        if (start < 0 || end <= 0 || end - start <= 0 || cs == null || (len = cs.length) - start <= 0 || end > len)
            return 0;
        char c = cs[start];
        if (c == negativeSign) {
            len = -1;
            h = 0;
            lim = length1Byte + 1;
        } else if (c == positiveSign) {
            len = 1;
            h = 0;
            lim = length1Byte + 1;
        } else if ((h = fromEncoded[c & 127]) < 0)
            return 0;
        else {
            len = 1;
            lim = length1Byte;
        }
        byte data = (byte) h;
        for (int i = start + 1; i < end && i < start + lim; i++) {
            if ((h = fromEncoded[cs[i] & 127]) < 0)
                return (byte) (data * len);
            data *= base;
            data += h;
        }
        return (byte) (data * len);
    }

    /**
     * Converts the bits of the given {@code number} to this Base as unsigned, returning a new String.
     * This always uses the same number of chars in any String it returns, as long as the Base is the same.
     * The digits this outputs can be read back with {@link #readDoubleExact}, but not {@link #readDouble}.
     * Because this writes the bits of its double input (where the bits are a long), it can use the code that
     * write a long in this Base, and it doesn't involve any rounding to a String representation. That is
     * why the reader for this format is called "Exact."
     *
     * @param number any double
     * @return a new String containing the bits of {@code number} in the radix this specifies.
     */
    public String unsigned(double number) {
        return paddingChar + unsigned(BitConversion.doubleToRawLongBits(number));
    }

    /**
     * Converts the bits of the given {@code number} to this Base as unsigned, appending the result to
     * {@code builder}.
     * The digits this outputs can be read back with {@link #readDoubleExact}, but not {@link #readDouble}.
     * Because this writes the bits of its double input (where the bits are a long), it can use the code that
     * write a long in this Base, and it doesn't involve any rounding to a String representation. That is
     * why the reader for this format is called "Exact."
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any double
     * @return {@code builder}, with the bits of {@code number} appended in the radix this specifies
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendUnsigned(T builder, double number) {
        try {
            builder.append(paddingChar);
            appendUnsigned(builder, BitConversion.doubleToRawLongBits(number));
        } catch (IOException ignored) {
        }
        return builder;
    }

    /**
     * Converts the bits of the given {@code number} to this Base as signed, returning a new String.
     * This can vary in how many chars it uses, since it does not show leading zeroes and may use a {@code -} sign.
     * The digits this outputs can be read back with {@link #readDoubleExact}, but not {@link #readDouble}.
     * Because this writes the bits of its double input (where the bits are a long), it can use the code that
     * write a long in this Base, and it doesn't involve any rounding to a String representation. That is
     * why the reader for this format is called "Exact."
     *
     * @param number any double
     * @return a new String containing {@code number} in the radix this specifies.
     */
    public String signed(double number) {
        return signed(BitConversion.doubleToReversedLongBits(number));
    }

    /**
     * Converts the bits of the given {@code number} to this Base as signed, appending the result to
     * {@code builder}. This can vary in how many chars it uses, since it does not show leading zeroes and may use a
     * {@code -} sign.
     * The digits this outputs can be read back with {@link #readDoubleExact}, but not {@link #readDouble}.
     * Because this writes the bits of its double input (where the bits are a long), it can use the code that
     * write a long in this Base, and it doesn't involve any rounding to a String representation. That is
     * why the reader for this format is called "Exact."
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any double
     * @return {@code builder}, with the encoded {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendSigned(T builder, double number) {
        return appendSigned(builder, BitConversion.doubleToReversedLongBits(number));
    }

    /**
     * Converts the given {@code number} to a base-10 representation that may use decimal or scientific notation.
     * This switches to scientific notation when a value would use a base-10 exponent smaller than -3 or larger than 7.
     * Returns a new String.
     * This can vary in how many chars it uses, but won't use more than 24.
     * The digits this outputs can be read back with {@link #readDouble}, but not {@link #readDoubleExact}.
     *
     * @param number any double
     * @return a new String containing {@code number} in either decimal or scientific notation, always base-10
     */
    public String general(double number) {
        return RyuDouble.general(number);
    }

    /**
     * Converts the given {@code number} to a base-10 representation that may use decimal or scientific notation,
     * appending the result to {@code builder}. This switches to scientific notation when a value would use a base-10
     * exponent smaller than -3 or larger than 7. This can vary in how many chars it uses, but won't use more than 24.
     * The digits this outputs can be read back with {@link #readDouble}, but not {@link #readDoubleExact}.
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any double
     * @return {@code builder}, with the base-10 {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendGeneral(T builder, double number) {
        return RyuDouble.appendGeneral(builder, number);
    }

    /**
     * Converts the given {@code number} to a base-10 representation that may use decimal or scientific notation.
     * This switches to scientific notation when a value would use a base-10 exponent smaller than -3 or larger than 7.
     * Returns a new String.
     * This can vary in how many chars it uses, but won't use more than 24.
     * The digits this outputs can be read back with {@link #readDouble}, but not {@link #readDoubleExact}.
     *
     * @param number any double
     * @param capitalize if true and if scientific notation is used, this will use 'E' for the exponent; 'e' otherwise
     * @return a new String containing {@code number} in either decimal or scientific notation, always base-10
     */
    public String general(double number, boolean capitalize) {
        return RyuDouble.general(number, capitalize ? 'E' : 'e');
    }

    /**
     * Converts the given {@code number} to a base-10 representation that may use decimal or scientific notation,
     * appending the result to {@code builder}. This switches to scientific notation when a value would use a base-10
     * exponent smaller than -3 or larger than 7. This can vary in how many chars it uses, but won't use more than 24.
     * The digits this outputs can be read back with {@link #readDouble}, but not {@link #readDoubleExact}.
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any double
     * @param capitalize if true and if scientific notation is used, this will use 'E' for the exponent; 'e' otherwise
     * @return {@code builder}, with the base-10 {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendGeneral(T builder, double number, boolean capitalize) {
        return RyuDouble.appendGeneral(builder, number, capitalize ? 'E' :'e');
    }

    /**
     * Converts the given {@code number} to a base-10 representation that may use decimal or scientific notation.
     * This switches to scientific notation when a value would use a base-10 exponent smaller than -10 or larger than
     * 10; because this prints a much wider range with decimal format than {@link #general(double)}, this is more
     * "friendly" to humans.
     * Returns a new String.
     * This can vary in how many chars it uses, but won't use more than 32.
     * The digits this outputs can be read back with {@link #readDouble}, but not {@link #readDoubleExact}.
     *
     * @param number any double
     * @return a new String containing {@code number} in either decimal or scientific notation, always base-10
     */
    public String friendly(double number) {
        return RyuDouble.friendly(number);
    }

    /**
     * Converts the given {@code number} to a base-10 representation that may use decimal or scientific notation,
     * appending the result to {@code builder}.
     * This switches to scientific notation when a value would use a base-10 exponent smaller than -10 or larger than
     * 10; because this prints a much wider range with decimal format than {@link #general(double)}, this is more
     * "friendly" to humans.
     * This can vary in how many chars it uses, but won't use more than 32.
     * The digits this outputs can be read back with {@link #readDouble}, but not {@link #readDoubleExact}.
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any double
     * @return {@code builder}, with the base-10 {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendFriendly(T builder, double number) {
        return RyuDouble.appendFriendly(builder, number);
    }

    /**
     * Converts the given {@code number} to a base-10 representation that uses scientific notation.
     * Returns a new String.
     * This can vary in how many chars it uses, but won't use more than 24.
     * The digits this outputs can be read back with {@link #readDouble}, but not {@link #readDoubleExact}.
     *
     * @param number any double
     * @return a new String containing {@code number} in scientific notation, always base-10
     */
    public String scientific(double number) {
        return RyuDouble.scientific(number);
    }

    /**
     * Converts the given {@code number} to a base-10 representation that uses scientific notation,
     * appending the result to {@code builder}. This can vary in how many chars it uses, but won't use more than 24.
     * The digits this outputs can be read back with {@link #readDouble}, but not {@link #readDoubleExact}.
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any double
     * @return {@code builder}, with the base-10 {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendScientific(T builder, double number) {
        return RyuDouble.appendScientific(builder, number);
    }

    /**
     * Converts the given {@code number} to a base-10 representation that uses scientific notation.
     * Returns a new String.
     * This can vary in how many chars it uses, but won't use more than 24.
     * The digits this outputs can be read back with {@link #readDouble}, but not {@link #readDoubleExact}.
     *
     * @param number any double
     * @param capitalize if true and if scientific notation is used, this will use 'E' for the exponent; 'e' otherwise
     * @return a new String containing {@code number} in scientific notation, always base-10
     */
    public String scientific(double number, boolean capitalize) {
        return RyuDouble.scientific(number, capitalize ? 'E' :'e');
    }
    /**
     * Converts the given {@code number} to a base-10 representation that uses scientific notation,
     * appending the result to {@code builder}. This can vary in how many chars it uses, but won't use more than 24.
     * The digits this outputs can be read back with {@link #readDouble}, but not {@link #readDoubleExact}.
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any double
     * @param capitalize if true and if scientific notation is used, this will use 'E' for the exponent; 'e' otherwise
     * @return {@code builder}, with the base-10 {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendScientific(T builder, double number, boolean capitalize) {
        return RyuDouble.appendScientific(builder, number, capitalize ? 'E' :'e');
    }

    /**
     * Converts the given {@code number} to a base-10 representation that uses decimal notation.
     * Returns a new String. This allocates a temporary StringBuilder internally, and you may instead want to reuse a
     * StringBuilder with {@link #appendDecimal(CharSequence, double)}.
     * This can vary in how many chars it uses, and can rarely use hundreds.
     * The digits this outputs can be read back with {@link #readDouble}, but not {@link #readDoubleExact}.
     *
     * @param number any double
     * @return a new String containing {@code number} in decimal notation, always base-10
     */
    public String decimal(double number) {
        return RyuDouble.decimal(number);
    }

    /**
     * Converts the given {@code number} to a base-10 representation that uses decimal notation.
     * Returns a new String. This allocates a temporary StringBuilder internally, and you may instead want to reuse a
     * StringBuilder with {@link #appendDecimal(CharSequence, double, int)}.
     * You can specify how long the returned String is permitted to be using {@code lengthLimit}. The length limit
     * should be at least 3 (to allow at least the fewest number of digits, such as in 1.5) and at most about 1000
     * (though this should never actually return a String that long on its own, it will add padding to meet the limit).
     * If the output would normally be shorter than {@code lengthLimit}, then this will pad the output with zeros at the
     * end. If the output would normally be longer than {@code lengthLimit}, this truncates trailing digits rather
     * than rounding (sorry).
     * The digits this outputs can be read back with {@link #readDouble}, but not {@link #readDoubleExact}.
     *
     * @param number any double
     * @param lengthLimit an int that should be between 3 and 1000, used as the maximum length for the returned String
     * @return a new String containing {@code number} in decimal notation, always base-10
     */
    public String decimal(double number, int lengthLimit) {
        return RyuDouble.decimal(number, lengthLimit);
    }
    /**
     * Converts the given {@code number} to a base-10 representation that uses decimal notation.
     * Returns a new String. You may instead want to reuse a
     * StringBuilder or other Appendable CharSequence with {@link #appendDecimal(CharSequence, double, int, int)}.
     * You can specify how long the returned String is permitted to be using {@code lengthLimit}. The length limit
     * should be at least 3 (to allow at least the fewest number of digits, such as in 1.5) and at most about 1000
     * (though this should never actually return a String that long on its own, it will add padding to meet the limit).
     * If the output would normally be shorter than {@code lengthLimit}, then this will pad the output with zeros at the
     * end. If the output would normally be longer than {@code lengthLimit}, this truncates trailing digits rather
     * than rounding (sorry). You can limit the amount of digits after the decimal point with {@code precision}. If
     * precision is negative, the digits will not be limited; if precision is greater than 0,
     * then it will be used to limit decimal digits.
     * The digits this outputs can be read back with {@link #readDouble}, but not {@link #readDoubleExact} .
     *
     * @param number any double
     * @param lengthLimit an int that should be between 3 and 1000, used as the maximum length for the returned String
     * @param precision how many decimal places to show; if negative, they will not be limited
     * @return a new String containing {@code number} in decimal notation, always base-10
     */
    public String decimal(double number, int lengthLimit, int precision) {
        return RyuDouble.decimal(number, lengthLimit, precision);
    }


    /**
     * Converts the given {@code number} to a base-10 representation that uses decimal notation,
     * appending the result to {@code builder}. This can vary in how many chars it uses, and can rarely use hundreds.
     * The digits this outputs can be read back with {@link #readDouble}, but not {@link #readDoubleExact}.
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any double
     * @return {@code builder}, with the base-10 {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendDecimal(T builder, double number) {
        return RyuDouble.appendDecimal(builder, number);
    }

    /**
     * Converts the given {@code number} to a base-10 representation that uses decimal notation,
     * appending the result to {@code builder}.
     * You can specify how long the appended text is permitted to be using {@code lengthLimit}. The length limit
     * should be at least 3 (to allow at least the fewest number of digits, such as in 1.5) and at most about 1000
     * (though this should never actually append that much on its own, it will add padding to meet the limit).
     * If the output would normally be shorter than {@code lengthLimit}, then this will pad the output with zeros at the
     * end. If the output would normally be longer than {@code lengthLimit}, this truncates trailing digits rather
     * than rounding (sorry).
     * The digits this outputs can be read back with {@link #readDouble}, but not {@link #readDoubleExact}.
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any double
     * @param lengthLimit an int that should be between 3 and 1000, used as the maximum length for the appended section
     * @return {@code builder}, with the base-10 {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendDecimal(T builder, double number, int lengthLimit) {
        return RyuDouble.appendDecimal(builder, number, lengthLimit);
    }

    /**
     * Converts the given {@code number} to a base-10 representation that uses decimal notation,
     * appending the result to {@code builder}.
     * You can specify how long the appended text is permitted to be using {@code lengthLimit}. The length limit
     * should be at least 3 (to allow at least the fewest number of digits, such as in 1.5) and at most about 1000
     * (though this should never actually append that much on its own, it will add padding to meet the limit).
     * If the output would normally be shorter than {@code lengthLimit}, then this will pad the output with zeros at the
     * end. If the output would normally be longer than {@code lengthLimit}, this truncates trailing digits rather
     * than rounding (sorry). You can limit the amount of digits after the decimal point with {@code precision}. If
     * precision is negative, the digits will not be limited; if precision is greater than 0,
     * then it will be used to limit decimal digits.
     * The digits this outputs can be read back with {@link #readDouble}, but not {@link #readDoubleExact}.
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any double
     * @param lengthLimit an int that should be between 3 and 1000, used as the maximum length for the appended section
     * @param precision how many decimal places to show; if negative, they will not be limited
     * @return {@code builder}, with the base-10 {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendDecimal(T builder, double number, int lengthLimit, int precision) {
        return RyuDouble.appendDecimal(builder, number, lengthLimit, precision);
    }

    /**
     * Reads in a CharSequence containing only the digits present in this Base, with an optional sign at the
     * start, and returns the double those bits represent, or 0.0 if nothing could be read. The leading sign can be
     * {@link #positiveSign} or {@link #negativeSign} if present, and is almost always '+' or '-'.
     * This is meant entirely for non-human-editable content, and the digit strings this can read
     * will almost always be produced by {@link #signed(double)}, {@link #unsigned(double)}, or their append versions.
     * This cannot read the base-10 strings produced by {@link #general(double)}, {@link #scientific(double)},
     * {@link #decimal(double)}, {@link #friendly(double)}, or their append versions; use
     * {@link #readDouble(CharSequence)} for that.
     * <br>
     * This doesn't throw on invalid input, instead returning 0 if the first char is not a valid digit, or
     * stopping the parse process early if an invalid digit is read before end is reached. If the parse is stopped
     * early, this behaves as you would expect for a number with fewer digits, and simply doesn't fill the larger places.
     *
     * @param cs a CharSequence, such as a String, containing only the digits in this Base and/or an optional initial sign (usually + or -)
     * @return the double that cs represents
     */
    public double readDoubleExact(final CharSequence cs) {
        return readDoubleExact(cs, 0, cs == null ? 0 : cs.length());
    }

    /**
     * Reads in a CharSequence containing only the digits present in this Base, with an optional sign at the
     * start, and returns the double those bits represent, or 0.0 if nothing could be read.  The leading sign can be
     * {@link #positiveSign} or {@link #negativeSign} if present, and is almost always '+' or '-'.
     * This is meant entirely for non-human-editable content, and the digit strings this can read
     * will almost always be produced by {@link #signed(double)}, {@link #unsigned(double)}, or their append versions.
     * This cannot read the base-10 strings produced by {@link #general(double)}, {@link #scientific(double)},
     * {@link #decimal(double)}, {@link #friendly(double)}, or their append versions; use
     * {@link #readDouble(CharSequence, int, int)} for that.
     * <br>
     * If this Base's {@link #paddingChar} is the character at the {@code start} of {@code cs}, this will treat the
     * input as the output of {@link #unsigned(double)}; otherwise, it will be treated as the output of
     * {@link #signed(double)}. Some care should be taken if the paddingChar is used for other purposes; some code may
     * use it as a separator because it will never appear as a digit, and that code should stick to using signed() to
     * produce output that this can parse.
     * <br>
     * This doesn't throw on invalid input, instead returning 0 if the first char is not a valid digit, or
     * stopping the parse process early if an invalid digit is read before end is reached. If the parse is stopped
     * early, this behaves as you would expect for a number with fewer digits, and simply doesn't fill the larger places.
     *
     * @param cs    a CharSequence, such as a String, containing only the digits in this Base and/or an optional initial sign (usually + or -)
     * @param start the (inclusive) first character position in cs to read
     * @param end   the (exclusive) last character position in cs to read (this after reading enough chars to represent the largest possible value)
     * @return the double that cs represents
     */
    public double readDoubleExact(final CharSequence cs, final int start, int end) {
        if(cs == null || cs.length() == 0) return 0.0;
        if(cs.charAt(start) == paddingChar) return BitConversion.longBitsToDouble(readLong(cs, start+1, end));
        return BitConversion.reversedLongBitsToDouble(readLong(cs, start, end));
    }

    /**
     * Reads in a char array containing only the digits present in this Base, with an optional sign at the
     * start, and returns the double those bits represent, or 0.0 if nothing could be read.  The leading sign can be
     * {@link #positiveSign} or {@link #negativeSign} if present, and is almost always '+' or '-'.
     * This is meant entirely for non-human-editable content, and the digit strings this can read
     * will almost always be produced by {@link #signed(double)}, {@link #unsigned(double)}, or their append versions.
     * This cannot read the base-10 strings produced by {@link #general(double)}, {@link #scientific(double)},
     * {@link #decimal(double)}, {@link #friendly(double)}, or their append versions; use
     * {@link #readDouble(char[], int, int)} for that.
     * <br>
     * If this Base's {@link #paddingChar} is the character at the {@code start} of {@code cs}, this will treat the
     * input as the output of {@link #unsigned(double)}; otherwise, it will be treated as the output of
     * {@link #signed(double)}. Some care should be taken if the paddingChar is used for other purposes; some code may
     * use it as a separator because it will never appear as a digit, and that code should stick to using signed() to
     * produce output that this can parse.
     * <br>
     * This doesn't throw on invalid input, instead returning 0 if the first char is not a valid digit, or
     * stopping the parse process early if an invalid digit is read before end is reached. If the parse is stopped
     * early, this behaves as you would expect for a number with fewer digits, and simply doesn't fill the larger places.
     *
     * @param cs    a char array containing only the digits in this Base and/or an optional initial sign (usually + or -)
     * @param start the (inclusive) first character position in cs to read
     * @param end   the (exclusive) last character position in cs to read (this after reading enough chars to represent the largest possible value)
     * @return the double that cs represents
     */
    public double readDoubleExact(final char[] cs, final int start, int end) {
        if(cs == null || cs.length == 0) return 0.0;
        if(cs[start] == paddingChar) return BitConversion.longBitsToDouble(readLong(cs, start+1, end));
        return BitConversion.reversedLongBitsToDouble(readLong(cs, start, end));
    }

    /**
     * Reads a double from the given {@code str}, stopping reading at the end of the number. If {@code str} is null
     * or empty, this returns {@code 0.0} rather than throwing an exception. This only correctly handles decimal or
     * scientific notation formats (in a format string, "%f", "%e", and "%g" will work, but "%a" will not).
     * This can read in the format produced by {@link #decimal(double)}, {@link #scientific(double)},
     * {@link #friendly(double)}, or {@link #general(double)}, but not {@link #signed(double)} or
     * {@link #unsigned(double)}. Use {@link #readDoubleExact} to read in signed() or unsigned() output.
     * <br>
     * Much of this method is from the Apache Commons Lang method NumberUtils.isCreatable(String),
     * <a href="https://github.com/apache/commons-lang/blob/469013a4f5a5cb666b35d72122690bb7f355c0b5/src/main/java/org/apache/commons/lang3/math/NumberUtils.java#L1601">available here</a>.
     * This does more by validating the range that a double may be in and returning that double.
     * This may allocate in several places, such as to create a substring so that {@link Double#parseDouble(String)} can
     * run on it. Reading in floating-point numbers without ever allocating seems to be a tremendous challenge, and this
     * library only does so with the (non-human-readable) {@link #readDoubleExact} methods.
     *
     * @param str a CharSequence, such as a String, that may contain a valid double that can be parsed
     * @return the double parsed from as much of str this could read from, or 0.0 if no valid double could be read
     */
    public double readDouble(final CharSequence str) {
        return readDouble(str, 0, Integer.MAX_VALUE);
    }

    /**
     * Reads a double from as much as possible of the range from {@code begin} and {@code end} in {@code str}. Here,
     * {@code begin} and {@code end} are indices in the given {@code CharSequence}, and end must be greater than begin.
     * If begin is negative, it will be clamped to be treated as {@code 0}. If end is greater
     * than the length of {@code str}, it will be clamped to be treated as {@code str.length()}. If {@code str} is null
     * or empty, this returns {@code 0.0} rather than throwing an exception. This only correctly handles decimal or
     * scientific notation formats (in a format string, "%f", "%e", and "%g" will work, but "%a" will not).
     * This can read in the format produced by {@link #decimal(double)}, {@link #scientific(double)},
     * {@link #friendly(double)}, or {@link #general(double)}, but not {@link #signed(double)} or
     * {@link #unsigned(double)}. Use {@link #readDoubleExact} to read in signed() or unsigned() output.
     * <br>
     * Much of this method is from the Apache Commons Lang method NumberUtils.isCreatable(String),
     * <a href="https://github.com/apache/commons-lang/blob/469013a4f5a5cb666b35d72122690bb7f355c0b5/src/main/java/org/apache/commons/lang3/math/NumberUtils.java#L1601">available here</a>.
     * This does more by validating the range that a double may be in and returning that double.
     * This may allocate in several places, such as to create a substring so that {@link Double#parseDouble(String)} can
     * run on it. Reading in floating-point numbers without ever allocating seems to be a tremendous challenge, and this
     * library only does so with the (non-human-readable) {@link #readDoubleExact} methods.
     *
     * @param str a CharSequence, such as a String, that may contain a valid double that can be parsed
     * @param begin the inclusive index to start reading at
     * @param end the exclusive index to stop reading before
     * @return the double parsed from as much of str this could read from, or 0.0 if no valid double could be read
     */
    public double readDouble(final CharSequence str, int begin, int end) {
        if (str == null || (begin = Math.max(begin, 0)) >= end || str.length() < (end = Math.min(str.length(), end)) - begin) {
            return 0.0;
        }
        boolean hasExp = false;
        boolean hasDecPoint = false;
        boolean allowSigns = false;
        boolean foundDigit = false;

        while (str.charAt(begin) <= ' ') {
            ++begin;
        }
        if(begin >= end) return 0.0;

        // deal with any possible sign up front
        char first = str.charAt(begin);
        final int start = first == '-' || first == '+' ? begin + 1 : begin;

        // we only check the first character because it's all we need to confirm a String is "NaN" or a truncation.
        // truncations can happen when decimal(double, int) specifies a low length limit.
        if(
                end - start >= 1 && str.charAt(start) == 'N'
//                && str.charAt(start+1) == 'a' && str.charAt(start+2) == 'N'
        )
            return Double.NaN;
        // we only check the first character because it's all we need to confirm a String is "Infinity" or a truncation.
        if(
                end - start >= 1 && str.charAt(start) == 'I'
//                && str.charAt(start+1) == 'n'
//                && str.charAt(start+2) == 'f' && str.charAt(start+3) == 'i' && str.charAt(start+4) == 'n'
//                && str.charAt(start+5) == 'i' && str.charAt(start+6) == 't' && str.charAt(start+7) == 'y'
        )
            return first == '-' ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;

        end--; // don't want to loop to the last char, check it afterward for type qualifiers
        int i = start;
        // loop to the next to last char or to the last char if we need another digit to
        // make a valid number (e.g. chars[0..5] = "1234E")
        while (i < end) {
            char ith = str.charAt(i);

            if (ith >= '0' && ith <= '9') {
                foundDigit = true;
                allowSigns = false;

            } else if (ith == '.') {
                if (hasDecPoint || hasExp) {
                    // two decimal points or dec in exponent, strips off second point and later
                    try {
                        return Double.parseDouble(str.toString().substring(begin, i));
                    } catch (Exception ignored){
                        return 0.0;
                    }
                }
                hasDecPoint = true;
            } else if (ith == 'e' || ith == 'E') {
                if (hasExp) {
                    // two E's, strips off the second E and later
                    try {
                        return Double.parseDouble(str.toString().substring(begin, i));
                    } catch (Exception ignored){
                        return 0.0;
                    }
                }
                if (!foundDigit) {
                    // strips off E and later
                    try {
                        return Double.parseDouble(str.toString().substring(begin, i));
                    } catch (Exception ignored){
                        return 0.0;
                    }
                }
                hasExp = true;
                allowSigns = true;
            } else if (ith == '+' || ith == '-') {
                if (!allowSigns) {
                    try {
                        return Double.parseDouble(str.toString().substring(begin, i));
                    } catch (Exception ignored){
                        return 0.0;
                    }
                }
                allowSigns = false;
                foundDigit = false; // we need a digit after the E
            } else {
                try {
                    return Double.parseDouble(str.toString().substring(begin, i));
                } catch (Exception ignored){
                    return 0.0;
                }
            }
            i++;
        }
        if (i <= end) {
            char ith = str.charAt(i);
            if (ith >= '0' && ith <= '9') {
                // no type qualifier, OK, use this last char
                try {
                    return Double.parseDouble(str.toString().substring(begin, i+1));
                } catch (Exception ignored){
                    return 0.0;
                }
            }
            if (ith == 'e' || ith == 'E') {
                // can't have an E at the last char, strip it off (and later)
                try {
                    return Double.parseDouble(str.toString().substring(begin, i));
                } catch (Exception ignored){
                    return 0.0;
                }
            }
            if (ith == '.') {
                if (hasDecPoint || hasExp) {
                    // two decimal points or dec in exponent, strip off second point and later
                    try {
                        return Double.parseDouble(str.toString().substring(begin, i));
                    } catch (Exception ignored){
                        return 0.0;
                    }
                }
                // single trailing decimal point after non-exponent is ok
                try {
                    return Double.parseDouble(str.toString().substring(begin, foundDigit ? i + 1 : i));
                } catch (Exception ignored){
                    return 0.0;
                }
            }
            // last character is out of usable area
            try {
                return Double.parseDouble(str.toString().substring(begin, i));
            } catch (Exception ignored){
                return 0.0;
            }
        }
        // allowSigns is true iff the val ends in 'E'
        // check foundDigit to make sure weird stuff like '.' and '1E-' doesn't pass
        if(!allowSigns && foundDigit){
            try {
                return Double.parseDouble(str.toString().substring(begin, i));
            } catch (Exception ignored){
                return 0.0;
            }
        }
        return 0.0;
    }

    /**
     * Reads a double from as much as possible of the range from {@code begin} and {@code end} in {@code str}. Here,
     * {@code begin} and {@code end} are indices in the given {@code char[]}, and end must be greater than begin.
     * If begin is negative, it will be clamped to be treated as {@code 0}. If end is greater
     * than the length of {@code str}, it will be clamped to be treated as {@code str.length}. If {@code str} is null
     * or empty, this returns {@code 0.0} rather than throwing an exception. This only correctly handles decimal or
     * scientific notation formats (in a format string, "%f", "%e", and "%g" will work, but "%a" will not).
     * This can read in the format produced by {@link #decimal(double)}, {@link #scientific(double)},
     * {@link #friendly(double)}, or {@link #general(double)}, but not {@link #signed(double)} or
     * {@link #unsigned(double)}. Use {@link #readDoubleExact} to read in signed() or unsigned() output.
     * <br>
     * Much of this method is from the Apache Commons Lang method NumberUtils.isCreatable(String),
     * <a href="https://github.com/apache/commons-lang/blob/469013a4f5a5cb666b35d72122690bb7f355c0b5/src/main/java/org/apache/commons/lang3/math/NumberUtils.java#L1601">available here</a>.
     * This does more by validating the range that a double may be in and returning that double.
     * This may allocate in several places, such as to create a substring so that {@link Double#parseDouble(String)} can
     * run on it. Reading in floating-point numbers without ever allocating seems to be a tremendous challenge, and this
     * library only does so with the (non-human-readable) {@link #readDoubleExact} methods.
     *
     * @param str a char array that may contain a valid double that can be parsed
     * @param begin the inclusive index to start reading at
     * @param end the exclusive index to stop reading before
     * @return the double parsed from as much of str this could read from, or 0.0 if no valid double could be read
     */
    public double readDouble(final char[] str, int begin, int end) {
        if (str == null || (begin = Math.max(begin, 0)) >= end || str.length < (end = Math.min(str.length, end)) - begin) {
            return 0.0;
        }
        boolean hasExp = false;
        boolean hasDecPoint = false;
        boolean allowSigns = false;
        boolean foundDigit = false;

        while (str[begin] <= ' ') {
            ++begin;
        }
        if(begin >= end) return 0.0;

        // deal with any possible sign up front
        char first = str[begin];
        final int start = first == '-' || first == '+' ? begin + 1 : begin;

        // we only check the first character because it's all we need to confirm a String is "NaN" or a truncation.
        // truncations can happen when decimal(float, int) specifies a low length limit.
        if(
                end - start >= 1 && str[start] == 'N'
//                 && str[start+1] == 'a' && str[start+2] == 'N'
        )
            return Double.NaN;
        // we only check the first character because it's all we need to confirm a String is "Infinity" or a truncation.
        if(
                end - start >= 1 && str[start] == 'I'
//                        && str[start+1] == 'n' && str[start+2] == 'f'
//                        && str[start+3] == 'i' && str[start+4] == 'n' && str[start+5] == 'i'
//                        && str[start+6] == 't' && str[start+7] == 'y'
        )
            return first == '-' ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;

        end--; // don't want to loop to the last char, check it afterward for type qualifiers
        int i = start;
        // loop to the next to last char or to the last char if we need another digit to
        // make a valid number (e.g. chars[0..5] = "1234E")
        while (i < end) {
            char ith = str[i];

            if (ith >= '0' && ith <= '9') {
                foundDigit = true;
                allowSigns = false;

            } else if (ith == '.') {
                if (hasDecPoint || hasExp) {
                    // two decimal points or dec in exponent, strips off second point and later
                    try {
                        return Double.parseDouble(String.valueOf(str, begin, i - begin));
                    } catch (Exception ignored){
                        return 0.0;
                    }
                }
                hasDecPoint = true;
            } else if (ith == 'e' || ith == 'E') {
                if (hasExp) {
                    // two E's, strips off the second E and later
                    try {
                        return Double.parseDouble(String.valueOf(str, begin, i - begin));
                    } catch (Exception ignored){
                        return 0.0;
                    }
                }
                if (!foundDigit) {
                    // strips off E and later
                    try {
                        return Double.parseDouble(String.valueOf(str, begin, i - begin));
                    } catch (Exception ignored){
                        return 0.0;
                    }
                }
                hasExp = true;
                allowSigns = true;
            } else if (ith == '+' || ith == '-') {
                if (!allowSigns) {
                    try {
                        return Double.parseDouble(String.valueOf(str, begin, i - begin));
                    } catch (Exception ignored){
                        return 0.0;
                    }
                }
                allowSigns = false;
                foundDigit = false; // we need a digit after the E
            } else {
                try {
                    return Double.parseDouble(String.valueOf(str, begin, i - begin));
                } catch (Exception ignored){
                    return 0.0;
                }
            }
            i++;
        }
        if (i <= end) {
            char ith = str[i];
            if (ith >= '0' && ith <= '9') {
                // no type qualifier, OK, use this last char
                try {
                    return Double.parseDouble(
                            String.valueOf(str, begin, i + 1 - begin));
                } catch (Exception ignored){
                    return 0.0;
                }
            }
            if (ith == 'e' || ith == 'E') {
                // can't have an E at the last char, strip it off (and later)
                try {
                    return Double.parseDouble(String.valueOf(str, begin, i - begin));
                } catch (Exception ignored){
                    return 0.0;
                }
            }
            if (ith == '.') {
                if (hasDecPoint || hasExp) {
                    // two decimal points or dec in exponent, strip off second point and later
                    try {
                        return Double.parseDouble(String.valueOf(str, begin, i - begin));
                    } catch (Exception ignored){
                        return 0.0;
                    }
                }
                // single trailing decimal point after non-exponent is ok
                try {
                    return Double.parseDouble(String.valueOf(str, begin, (foundDigit ? i + 1 : i) - begin));
                } catch (Exception ignored){
                    return 0.0;
                }
            }
            // last character is out of usable area
            try {
                return Double.parseDouble(String.valueOf(str, begin, i - begin));
            } catch (Exception ignored){
                return 0.0;
            }
        }
        // allowSigns is true iff the val ends in 'E'
        // check foundDigit to make sure weird stuff like '.' and '1E-' doesn't pass
        if(!allowSigns && foundDigit){
            try {
                return Double.parseDouble(String.valueOf(str, begin, i - begin));
            } catch (Exception ignored){
                return 0.0;
            }
        }
        return 0.0;
    }

    /**
     * Converts the bits of the given {@code number} to this Base as unsigned, returning a new String.
     * This always uses the same number of chars in any String it returns, as long as the Base is the same.
     * The digits this outputs can be read back with {@link #readFloatExact}, but not {@link #readFloat}.
     * Because this writes the bits of its float input (where the bits are an int), it can use the code that
     * write an int in this Base, and it doesn't involve any rounding to a String representation. That is
     * why the reader for this format is called "Exact."
     *
     * @param number any float
     * @return a new String containing the bits of {@code number} in the radix this specifies.
     */
    public String unsigned(float number) {
        return paddingChar+unsigned(BitConversion.floatToRawIntBits(number));
    }

    /**
     * Converts the bits of the given {@code number} to this Base as unsigned, appending the result to
     * {@code builder}.
     * The digits this outputs can be read back with {@link #readFloatExact}, but not {@link #readFloat}.
     * Because this writes the bits of its float input (where the bits are an int), it can use the code that
     * write an int in this Base, and it doesn't involve any rounding to a String representation. That is
     * why the reader for this format is called "Exact."
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any float
     * @return {@code builder}, with the bits of {@code number} appended in the radix this specifies
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendUnsigned(T builder, float number) {
        try {
            builder.append(paddingChar);
        } catch (IOException ignored) {
        }
        return appendUnsigned(builder, BitConversion.floatToRawIntBits(number));
    }

    /**
     * Converts the bits of the given {@code number} to this Base as signed, returning a new String.
     * This can vary in how many chars it uses, since it does not show leading zeroes and may use a {@code -} sign.
     * The digits this outputs can be read back with {@link #readFloatExact}, but not {@link #readFloat}.
     * Because this writes the bits of its float input (where the bits are an int), it can use the code that
     * write an int in this Base, and it doesn't involve any rounding to a String representation. That is
     * why the reader for this format is called "Exact."
     *
     * @param number any float
     * @return a new String containing {@code number} in the radix this specifies.
     */
    public String signed(float number) {
        return signed(BitConversion.floatToReversedIntBits(number));
    }

    /**
     * Converts the bits of the given {@code number} to this Base as signed, appending the result to
     * {@code builder}. This can vary in how many chars it uses, since it does not show leading zeroes and may use a
     * {@code -} sign.
     * The digits this outputs can be read back with {@link #readFloatExact}, but not {@link #readFloat}.
     * Because this writes the bits of its float input (where the bits are an int), it can use the code that
     * write an int in this Base, and it doesn't involve any rounding to a String representation. That is
     * why the reader for this format is called "Exact."
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any float
     * @return {@code builder}, with the encoded {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendSigned(T builder, float number) {
        return appendSigned(builder, BitConversion.floatToReversedIntBits(number));
    }

    /**
     * Converts the given {@code number} to a base-10 representation that may use decimal or scientific notation.
     * This switches to scientific notation when a value would use a base-10 exponent smaller than -3 or larger than 7.
     * Returns a new String.
     * This can vary in how many chars it uses, but won't use more than 15.
     * The digits this outputs can be read back with {@link #readFloat}, but not {@link #readFloatExact}.
     *
     * @param number any float
     * @return a new String containing {@code number} in either decimal or scientific notation, always base-10
     */
    public String general(float number) {
        return RyuFloat.general(number);
    }

    /**
     * Converts the given {@code number} to a base-10 representation that may use decimal or scientific notation,
     * appending the result to {@code builder}. This switches to scientific notation when a value would use a base-10
     * exponent smaller than -3 or larger than 7. This can vary in how many chars it uses, but won't use more than 15.
     * The digits this outputs can be read back with {@link #readFloat}, but not {@link #readFloatExact}.
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any float
     * @return {@code builder}, with the base-10 {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendGeneral(T builder, float number) {
        return RyuFloat.appendGeneral(builder, number);
    }

    /**
     * Converts the given {@code number} to a base-10 representation that may use decimal or scientific notation.
     * This switches to scientific notation when a value would use a base-10 exponent smaller than -3 or larger than 7.
     * Returns a new String.
     * This can vary in how many chars it uses, but won't use more than 15.
     * The digits this outputs can be read back with {@link #readFloat}, but not {@link #readFloatExact}.
     *
     * @param number any float
     * @param capitalize if true and if scientific notation is used, this will use 'E' for the exponent; 'e' otherwise
     * @return a new String containing {@code number} in either decimal or scientific notation, always base-10
     */
    public String general(float number, boolean capitalize) {
        return RyuFloat.general(number, capitalize ? 'E' : 'e');
    }

    /**
     * Converts the given {@code number} to a base-10 representation that may use decimal or scientific notation,
     * appending the result to {@code builder}. This switches to scientific notation when a value would use a base-10
     * exponent smaller than -3 or larger than 7. This can vary in how many chars it uses, but won't use more than 15.
     * The digits this outputs can be read back with {@link #readFloat}, but not {@link #readFloatExact}.
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any float
     * @param capitalize if true and if scientific notation is used, this will use 'E' for the exponent; 'e' otherwise
     * @return {@code builder}, with the base-10 {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendGeneral(T builder, float number, boolean capitalize) {
        return RyuFloat.appendGeneral(builder, number, capitalize ? 'E' :'e');
    }

    /**
     * Converts the given {@code number} to a base-10 representation that may use decimal or scientific notation.
     * This switches to scientific notation when a value would use a base-10 exponent smaller than -10 or larger than
     * 10; because this prints a much wider range with decimal format than {@link #general(float)}, this is more
     * "friendly" to humans.
     * Returns a new String.
     * This can vary in how many chars it uses, but won't use more than 32.
     * The digits this outputs can be read back with {@link #readFloat}, but not {@link #readFloatExact}.
     *
     * @param number any float
     * @return a new String containing {@code number} in either decimal or scientific notation, always base-10
     */
    public String friendly(float number) {
        return RyuFloat.friendly(number);
    }

    /**
     * Converts the given {@code number} to a base-10 representation that may use decimal or scientific notation,
     * appending the result to {@code builder}.
     * This switches to scientific notation when a value would use a base-10 exponent smaller than -10 or larger than
     * 10; because this prints a much wider range with decimal format than {@link #general(float)}, this is more
     * "friendly" to humans.
     * This can vary in how many chars it uses, but won't use more than 32.
     * The digits this outputs can be read back with {@link #readFloat}, but not {@link #readFloatExact}.
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any float
     * @return {@code builder}, with the base-10 {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendFriendly(T builder, float number) {
        return RyuFloat.appendFriendly(builder, number);
    }

    /**
     * Converts the given {@code number} to a base-10 representation that uses scientific notation.
     * Returns a new String.
     * This can vary in how many chars it uses, but won't use more than 15.
     * The digits this outputs can be read back with {@link #readFloat}, but not {@link #readFloatExact}.
     *
     * @param number any float
     * @return a new String containing {@code number} in scientific notation, always base-10
     */
    public String scientific(float number) {
        return RyuFloat.scientific(number);
    }

    /**
     * Converts the given {@code number} to a base-10 representation that uses scientific notation,
     * appending the result to {@code builder}. This can vary in how many chars it uses, but won't use more than 15.
     * The digits this outputs can be read back with {@link #readFloat}, but not {@link #readFloatExact}.
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any float
     * @return {@code builder}, with the base-10 {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendScientific(T builder, float number) {
        return RyuFloat.appendScientific(builder, number);
    }

    /**
     * Converts the given {@code number} to a base-10 representation that uses scientific notation.
     * Returns a new String.
     * This can vary in how many chars it uses, but won't use more than 24.
     * The digits this outputs can be read back with {@link #readFloat}, but not {@link #readFloatExact}.
     *
     * @param number any float
     * @param capitalize if true and if scientific notation is used, this will use 'E' for the exponent; 'e' otherwise
     * @return a new String containing {@code number} in scientific notation, always base-10
     */
    public String scientific(float number, boolean capitalize) {
        return RyuFloat.scientific(number, capitalize ? 'E' :'e');
    }
    /**
     * Converts the given {@code number} to a base-10 representation that uses scientific notation,
     * appending the result to {@code builder}. This can vary in how many chars it uses, but won't use more than 24.
     * The digits this outputs can be read back with {@link #readFloat}, but not {@link #readFloatExact}.
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any float
     * @param capitalize if true and if scientific notation is used, this will use 'E' for the exponent; 'e' otherwise
     * @return {@code builder}, with the base-10 {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendScientific(T builder, float number, boolean capitalize) {
        return RyuFloat.appendScientific(builder, number, capitalize ? 'E' :'e');
    }

    /**
     * Converts the given {@code number} to a base-10 representation that uses decimal notation.
     * Returns a new String. This allocates a temporary StringBuilder internally, and you may instead want to reuse a
     * StringBuilder with {@link #appendDecimal(CharSequence, float)}.
     * This can vary in how many chars it uses, and can rarely use hundreds.
     * The digits this outputs can be read back with {@link #readFloat}, but not {@link #readFloatExact}.
     *
     * @param number any float
     * @return a new String containing {@code number} in decimal notation, always base-10
     */
    public String decimal(float number) {
        return RyuFloat.decimal(number);
    }

    /**
     * Converts the given {@code number} to a base-10 representation that uses decimal notation.
     * Returns a new String. This allocates a temporary StringBuilder internally, and you may instead want to reuse a
     * StringBuilder with {@link #appendDecimal(CharSequence, float, int)}.
     * You can specify how long the returned String is permitted to be using {@code lengthLimit}. The length limit
     * should be at least 3 (to allow at least the fewest number of digits, such as in 1.5) and at most about 1000
     * (though this should never actually return a String that long on its own, it will add padding to meet the limit).
     * If the output would normally be shorter than {@code lengthLimit}, then this will pad the output with zeros at the
     * end. If the output would normally be longer than {@code lengthLimit}, this truncates trailing digits rather
     * than rounding (sorry).
     * The digits this outputs can be read back with {@link #readFloat}, but not {@link #readFloatExact}.
     *
     * @param number any float
     * @param lengthLimit an int that should be between 3 and 1000, used as the maximum length for the returned String
     * @return a new String containing {@code number} in decimal notation, always base-10
     */
    public String decimal(float number, int lengthLimit) {
        return RyuFloat.decimal(number, lengthLimit);
    }

    /**
     * Converts the given {@code number} to a base-10 representation that uses decimal notation.
     * Returns a new String. This allocates a temporary StringBuilder internally, and you may instead want to reuse a
     * StringBuilder with {@link #appendDecimal(CharSequence, float, int, int)}.
     * You can specify how long the returned String is permitted to be using {@code lengthLimit}. The length limit
     * should be at least 3 (to allow at least the fewest number of digits, such as in 1.5) and at most about 1000
     * (though this should never actually return a String that long on its own, it will add padding to meet the limit).
     * If the output would normally be shorter than {@code lengthLimit}, then this will pad the output with zeros at the
     * end. If the output would normally be longer than {@code lengthLimit}, this truncates trailing digits rather
     * than rounding (sorry). You can limit the amount of digits after the decimal point with {@code precision}. If
     * precision is negative, the digits will not be limited; if precision is greater than 0,
     * then it will be used to limit decimal digits.
     * The digits this outputs can be read back with {@link #readFloat}, but not {@link #readFloatExact}.
     *
     * @param number any float
     * @param lengthLimit an int that should be between 3 and 1000, used as the maximum length for the returned String
     * @param precision how many decimal places to show; if negative, they will not be limited
     * @return a new String containing {@code number} in decimal notation, always base-10
     */
    public String decimal(float number, int lengthLimit, int precision) {
        return RyuFloat.decimal(number, lengthLimit, precision);
    }

    /**
     * Converts the given {@code number} to a base-10 representation that uses decimal notation,
     * appending the result to {@code builder}. This can vary in how many chars it uses, and can rarely use hundreds.
     * The digits this outputs can be read back with {@link #readFloat}, but not {@link #readFloatExact}.
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any float
     * @return {@code builder}, with the base-10 {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendDecimal(T builder, float number) {
        return RyuFloat.appendDecimal(builder, number);
    }

    /**
     * Converts the given {@code number} to a base-10 representation that uses decimal notation,
     * appending the result to {@code builder}.
     * You can specify how long the appended text is permitted to be using {@code lengthLimit}. The length limit
     * should be at least 3 (to allow at least the fewest number of digits, such as in 1.5) and at most about 1000
     * (though this should never actually append that much on its own, it will add padding to meet the limit).
     * If the output would normally be shorter than {@code lengthLimit}, then this will pad the output with zeros at the
     * end. If the output would normally be longer than {@code lengthLimit}, this truncates trailing digits rather
     * than rounding (sorry).
     * The digits this outputs can be read back with {@link #readFloat}, but not {@link #readFloatExact}.
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any float
     * @param lengthLimit an int that should be between 3 and 1000, used as the maximum length for the appended section
     * @return {@code builder}, with the base-10 {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendDecimal(T builder, float number, int lengthLimit) {
        return RyuFloat.appendDecimal(builder, number, lengthLimit);
    }

    /**
     * Converts the given {@code number} to a base-10 representation that uses decimal notation,
     * appending the result to {@code builder}.
     * You can specify how long the appended text is permitted to be using {@code lengthLimit}. The length limit
     * should be at least 3 (to allow at least the fewest number of digits, such as in 1.5) and at most about 1000
     * (though this should never actually append that much on its own, it will add padding to meet the limit).
     * If the output would normally be shorter than {@code lengthLimit}, then this will pad the output with zeros at the
     * end. If the output would normally be longer than {@code lengthLimit}, this truncates trailing digits rather
     * than rounding (sorry). You can limit the amount of digits after the decimal point with {@code precision}. If
     * precision is negative, the digits will not be limited; if precision is greater than 0,
     * then it will be used to limit decimal digits.
     * The digits this outputs can be read back with {@link #readFloat}, but not {@link #readFloatExact}.
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any float
     * @param lengthLimit an int that should be between 3 and 1000, used as the maximum length for the appended section
     * @param precision how many decimal places to show; if negative, they will not be limited
     * @return {@code builder}, with the base-10 {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendDecimal(T builder, float number, int lengthLimit, int precision) {
        return RyuFloat.appendDecimal(builder, number, lengthLimit, precision);
    }

    /**
     * Reads in a CharSequence containing only the digits present in this Base, with an optional sign at the
     * start, and returns the float those bits represent, or 0.0 if nothing could be read.  The leading sign can be
     * {@link #positiveSign} or {@link #negativeSign} if present, and is almost always '+' or '-'.
     * This is meant entirely for non-human-editable content, and the digit strings this can read
     * will almost always be produced by {@link #signed(float)}, {@link #unsigned(float)}, or their append versions.
     * This cannot read the base-10 strings produced by {@link #general(float)}, {@link #scientific(float)},
     * {@link #decimal(float)}, {@link #friendly(float)}, or their append versions; use {@link #readFloat(CharSequence)}
     * for that.
     * <br>
     * This doesn't throw on invalid input, instead returning 0 if the first char is not a valid digit, or
     * stopping the parse process early if an invalid digit is read before end is reached. If the parse is stopped
     * early, this behaves as you would expect for a number with fewer digits, and simply doesn't fill the larger places.
     *
     * @param cs a CharSequence, such as a String, containing only the digits in this Base and/or an optional initial sign (usually + or -)
     * @return the float that cs represents
     */
    public float readFloatExact(final CharSequence cs) {
        return readFloatExact(cs, 0, cs == null ? 0 : cs.length());
    }

    /**
     * Reads in a CharSequence containing only the digits present in this Base, with an optional sign at the
     * start, and returns the float those bits represent, or 0.0 if nothing could be read.  The leading sign can be
     * {@link #positiveSign} or {@link #negativeSign} if present, and is almost always '+' or '-'.
     * This is meant entirely for non-human-editable content, and the digit strings this can read
     * will almost always be produced by {@link #signed(float)}, {@link #unsigned(float)}, or their append versions.
     * This cannot read the base-10 strings produced by {@link #general(float)}, {@link #scientific(float)},
     * {@link #decimal(float)}, {@link #friendly(float)}, or their append versions; use
     * {@link #readFloat(CharSequence, int, int)} for that.
     * <br>
     * If this Base's {@link #paddingChar} is the character at the {@code start} of {@code cs}, this will treat the
     * input as the output of {@link #unsigned(float)}; otherwise, it will be treated as the output of
     * {@link #signed(float)}. Some care should be taken if the paddingChar is used for other purposes; some code may
     * use it as a separator because it will never appear as a digit, and that code should stick to using signed() to
     * produce output that this can parse.
     * <br>
     * This doesn't throw on invalid input, instead returning 0 if the first char is not a valid digit, or
     * stopping the parse process early if an invalid digit is read before end is reached. If the parse is stopped
     * early, this behaves as you would expect for a number with fewer digits, and simply doesn't fill the larger places.
     *
     * @param cs    a CharSequence, such as a String, containing only the digits in this Base and/or an optional initial sign (usually + or -)
     * @param start the (inclusive) first character position in cs to read
     * @param end   the (exclusive) last character position in cs to read (this after reading enough chars to represent the largest possible value)
     * @return the float that cs represents
     */
    public float readFloatExact(final CharSequence cs, final int start, int end) {
        if(cs == null || cs.length() == 0) return 0f;
        if(cs.charAt(start) == paddingChar) return BitConversion.intBitsToFloat(readInt(cs, start+1, end));
        return BitConversion.reversedIntBitsToFloat(readInt(cs, start, end));
    }

    /**
     * Reads in a char array containing only the digits present in this Base, with an optional sign at the
     * start, and returns the float those bits represent, or 0.0 if nothing could be read.  The leading sign can be
     * {@link #positiveSign} or {@link #negativeSign} if present, and is almost always '+' or '-'.
     * This is meant entirely for non-human-editable content, and the digit strings this can read
     * will almost always be produced by {@link #signed(float)}, {@link #unsigned(float)}, or their append versions.
     * This cannot read the base-10 strings produced by {@link #general(float)}, {@link #scientific(float)},
     * {@link #decimal(float)}, {@link #friendly(float)}, or their append versions; use
     * {@link #readFloat(char[], int, int)} for that.
     * <br>
     * If this Base's {@link #paddingChar} is the character at the {@code start} of {@code cs}, this will treat the
     * input as the output of {@link #unsigned(float)}; otherwise, it will be treated as the output of
     * {@link #signed(float)}. Some care should be taken if the paddingChar is used for other purposes; some code may
     * use it as a separator because it will never appear as a digit, and that code should stick to using signed() to
     * produce output that this can parse.
     * <br>
     * This doesn't throw on invalid input, instead returning 0 if the first char is not a valid digit, or
     * stopping the parse process early if an invalid digit is read before end is reached. If the parse is stopped
     * early, this behaves as you would expect for a number with fewer digits, and simply doesn't fill the larger places.
     *
     * @param cs    a char array containing only the digits in this Base and/or an optional initial sign (usually + or -)
     * @param start the (inclusive) first character position in cs to read
     * @param end   the (exclusive) last character position in cs to read (this after reading enough chars to represent the largest possible value)
     * @return the float that cs represents
     */
    public float readFloatExact(final char[] cs, final int start, int end) {
        if(cs == null || cs.length == 0) return 0f;
        if(cs[start] == paddingChar) return BitConversion.intBitsToFloat(readInt(cs, start+1, end));
        return BitConversion.reversedIntBitsToFloat(readInt(cs, start, end));
    }

    /**
     * Reads a float from the given {@code str}, stopping reading at the end of the number. If {@code str} is null
     * or empty, this returns {@code 0.0f} rather than throwing an exception. This only correctly handles decimal or
     * scientific notation formats (in a format string, "%f", "%e", and "%g" will work, but "%a" will not).
     * This can read in the format produced by {@link #decimal(float)}, {@link #scientific(float)},
     * {@link #friendly(float)}, or {@link #general(float)}, but not {@link #signed(float)} or {@link #unsigned(float)}.
     * Use {@link #readFloatExact(CharSequence)} to read in signed() or unsigned() output.
     * <br>
     * Much of this method is from the Apache Commons Lang method NumberUtils.isCreatable(String),
     * <a href="https://github.com/apache/commons-lang/blob/469013a4f5a5cb666b35d72122690bb7f355c0b5/src/main/java/org/apache/commons/lang3/math/NumberUtils.java#L1601">available here</a>.
     * This does more by validating the range that a float may be in and returning that float.
     * This may allocate in several places, such as to create a substring so that {@link Float#parseFloat(String)} can
     * run on it. Reading in floating-point numbers without ever allocating seems to be a tremendous challenge, and this
     * library only does so with the (non-human-readable) {@link #readFloatExact} methods.
     *
     * @param str a CharSequence, such as a String, that may contain a valid float that can be parsed
     * @return the float parsed from as much of str this could read from, or 0.0f if no valid float could be read
     */
    public float readFloat(final CharSequence str) {
        return readFloat(str, 0, Integer.MAX_VALUE);
    }

    /**
     * Reads a float from as much as possible of the range from {@code begin} and {@code end} in {@code str}. Here,
     * {@code begin} and {@code end} are indices in the given {@code CharSequence}, and end must be greater than begin.
     * If begin is negative, it will be clamped to be treated as {@code 0}. If end is greater
     * than the length of {@code str}, it will be clamped to be treated as {@code str.length()}. If {@code str} is null
     * or empty, this returns {@code 0.0f} rather than throwing an exception. This only correctly handles decimal or
     * scientific notation formats (in a format string, "%f", "%e", and "%g" will work, but "%a" will not).
     * This can read in the format produced by {@link #decimal(float)}, {@link #scientific(float)},
     * {@link #friendly(float)}, or {@link #general(float)}, but not {@link #signed(float)} or {@link #unsigned(float)}.
     * Use {@link #readFloatExact(CharSequence, int, int)} to read in signed() or unsigned() output.
     * <br>
     * Much of this method is from the Apache Commons Lang method NumberUtils.isCreatable(String),
     * <a href="https://github.com/apache/commons-lang/blob/469013a4f5a5cb666b35d72122690bb7f355c0b5/src/main/java/org/apache/commons/lang3/math/NumberUtils.java#L1601">available here</a>.
     * This does more by validating the range that a float may be in and returning that float.
     * This may allocate in several places, such as to create a substring so that {@link Float#parseFloat(String)} can
     * run on it. Reading in floating-point numbers without ever allocating seems to be a tremendous challenge, and this
     * library only does so with the (non-human-readable) {@link #readFloatExact} methods.
     *
     * @param str a CharSequence, such as a String, that may contain a valid float that can be parsed
     * @param begin the inclusive index to start reading at
     * @param end the exclusive index to stop reading before
     * @return the float parsed from as much of str this could read from, or 0.0f if no valid float could be read
     */
    public float readFloat(final CharSequence str, int begin, int end) {
        if (str == null || (begin = Math.max(begin, 0)) >= end || str.length() < (end = Math.min(str.length(), end)) - begin) {
            return 0f;
        }
        boolean hasExp = false;
        boolean hasDecPoint = false;
        boolean allowSigns = false;
        boolean foundDigit = false;

        while (str.charAt(begin) <= ' ') {
            ++begin;
        }
        if(begin >= end) return 0f;

        // deal with any possible sign up front
        char first = str.charAt(begin);
        final int start = first == '-' || first == '+' ? begin + 1 : begin;

        // we only check the first character because it's all we need to confirm a String is "NaN" or a truncation.
        // truncations can happen when decimal(float, int) specifies a low length limit.
        if(
                end - start >= 1 && str.charAt(start) == 'N'
//                && str.charAt(start+1) == 'a' && str.charAt(start+2) == 'N'
        )
            return Float.NaN;
        // we only check the first character because it's all we need to confirm a String is "Infinity" or a truncation.
        if(
                end - start >= 1 && str.charAt(start) == 'I'
//                && str.charAt(start+1) == 'n'
//                && str.charAt(start+2) == 'f' && str.charAt(start+3) == 'i' && str.charAt(start+4) == 'n'
//                && str.charAt(start+5) == 'i' && str.charAt(start+6) == 't' && str.charAt(start+7) == 'y'
        )
            return first == '-' ? Float.NEGATIVE_INFINITY : Float.POSITIVE_INFINITY;

        end--; // don't want to loop to the last char, check it afterward for type qualifiers
        int i = start;
        // loop to the next to last char or to the last char if we need another digit to
        // make a valid number (e.g. chars[0..5] = "1234E")
        while (i < end) {
            char ith = str.charAt(i);

            if (ith >= '0' && ith <= '9') {
                foundDigit = true;
                allowSigns = false;

            } else if (ith == '.') {
                if (hasDecPoint || hasExp) {
                    // two decimal points or dec in exponent, strips off second point and later
                    try {
                        return Float.parseFloat(str.toString().substring(begin, i));
                    } catch (Exception ignored){
                        return 0f;
                    }
                }
                hasDecPoint = true;
            } else if (ith == 'e' || ith == 'E') {
                if (hasExp) {
                    // two E's, strips off the second E and later
                    try {
                        return Float.parseFloat(str.toString().substring(begin, i));
                    } catch (Exception ignored){
                        return 0f;
                    }
                }
                if (!foundDigit) {
                    // strips off E and later
                    try {
                        return Float.parseFloat(str.toString().substring(begin, i));
                    } catch (Exception ignored){
                        return 0f;
                    }
                }
                hasExp = true;
                allowSigns = true;
            } else if (ith == '+' || ith == '-') {
                if (!allowSigns) {
                    try {
                        return Float.parseFloat(str.toString().substring(begin, i));
                    } catch (Exception ignored){
                        return 0f;
                    }
                }
                allowSigns = false;
                foundDigit = false; // we need a digit after the E
            } else {
                try {
                    return Float.parseFloat(str.toString().substring(begin, i));
                } catch (Exception ignored){
                    return 0f;
                }
            }
            i++;
        }
        if (i <= end) {
            char ith = str.charAt(i);
            if (ith >= '0' && ith <= '9') {
                // no type qualifier, OK, use this last char
                try {
                    return Float.parseFloat(str.toString().substring(begin, i+1));
                } catch (Exception ignored){
                    return 0f;
                }
            }
            if (ith == 'e' || ith == 'E') {
                // can't have an E at the last char, strip it off (and later)
                try {
                    return Float.parseFloat(str.toString().substring(begin, i));
                } catch (Exception ignored){
                    return 0f;
                }
            }
            if (ith == '.') {
                if (hasDecPoint || hasExp) {
                    // two decimal points or dec in exponent, strip off second point and later
                    try {
                        return Float.parseFloat(str.toString().substring(begin, i));
                    } catch (Exception ignored){
                        return 0f;
                    }
                }
                // single trailing decimal point after non-exponent is ok
                try {
                    return Float.parseFloat(str.toString().substring(begin, foundDigit ? i + 1 : i));
                } catch (Exception ignored){
                    return 0f;
                }
            }
            // last character is out of usable area
            try {
                return Float.parseFloat(str.toString().substring(begin, i));
            } catch (Exception ignored){
                return 0f;
            }
        }
        // allowSigns is true iff the val ends in 'E'
        // check foundDigit to make sure weird stuff like '.' and '1E-' doesn't pass
        if(!allowSigns && foundDigit){
            try {
                return Float.parseFloat(str.toString().substring(begin, i));
            } catch (Exception ignored){
                return 0f;
            }
        }
        return 0f;
    }

    /**
     * Reads a float from as much as possible of the range from {@code begin} and {@code end} in {@code str}. Here,
     * {@code begin} and {@code end} are indices in the given {@code char[]}, and end must be greater than begin.
     * If begin is negative, it will be clamped to be treated as {@code 0}. If end is greater
     * than the length of {@code str}, it will be clamped to be treated as {@code str.length}. If {@code str} is null
     * or empty, this returns {@code 0.0f} rather than throwing an exception. This only correctly handles decimal or
     * scientific notation formats (in a format string, "%f", "%e", and "%g" will work, but "%a" will not).
     * This can read in the format produced by {@link #decimal(float)}, {@link #scientific(float)},
     * {@link #friendly(float)}, or {@link #general(float)}, but not {@link #signed(float)} or {@link #unsigned(float)}.
     * Use {@link #readFloatExact(char[], int, int)} to read in signed() or unsigned() output.
     * <br>
     * Much of this method is from the Apache Commons Lang method NumberUtils.isCreatable(String),
     * <a href="https://github.com/apache/commons-lang/blob/469013a4f5a5cb666b35d72122690bb7f355c0b5/src/main/java/org/apache/commons/lang3/math/NumberUtils.java#L1601">available here</a>.
     * This does more by validating the range that a float may be in and returning that float.
     * This may allocate in several places, such as to create a substring so that {@link Float#parseFloat(String)} can
     * run on it. Reading in floating-point numbers without ever allocating seems to be a tremendous challenge, and this
     * library only does so with the (non-human-readable) {@link #readFloatExact} methods.
     *
     * @param str a CharSequence, such as a String, that may contain a valid float that can be parsed
     * @param begin the inclusive index to start reading at
     * @param end the exclusive index to stop reading before
     * @return the float parsed from as much of str this could read from, or 0.0f if no valid float could be read
     */
    public float readFloat(final char[] str, int begin, int end) {
        if (str == null || (begin = Math.max(begin, 0)) >= end || str.length < (end = Math.min(str.length, end)) - begin) {
            return 0f;
        }
        boolean hasExp = false;
        boolean hasDecPoint = false;
        boolean allowSigns = false;
        boolean foundDigit = false;

        while (str[begin] <= ' ') {
            ++begin;
        }
        if(begin >= end) return 0f;

        // deal with any possible sign up front
        char first = str[begin];
        final int start = first == '-' || first == '+' ? begin + 1 : begin;

        // we only check the first character because it's all we need to confirm a String is "NaN" or a truncation.
        // truncations can happen when decimal(float, int) specifies a low length limit.
        if(
                end - start >= 1 && str[start] == 'N'
//                 && str[start+1] == 'a' && str[start+2] == 'N'
        )
            return Float.NaN;
        // we only check the first character because it's all we need to confirm a String is "Infinity" or a truncation.
        if(
                end - start >= 1 && str[start] == 'I'
//                        && str[start+1] == 'n' && str[start+2] == 'f'
//                        && str[start+3] == 'i' && str[start+4] == 'n' && str[start+5] == 'i'
//                        && str[start+6] == 't' && str[start+7] == 'y'
        )
            return first == '-' ? Float.NEGATIVE_INFINITY : Float.POSITIVE_INFINITY;

        end--; // don't want to loop to the last char, check it afterward for type qualifiers
        int i = start;
        // loop to the next to last char or to the last char if we need another digit to
        // make a valid number (e.g. chars[0..5] = "1234E")
        while (i < end) {
            char ith = str[i];

            if (ith >= '0' && ith <= '9') {
                foundDigit = true;
                allowSigns = false;

            } else if (ith == '.') {
                if (hasDecPoint || hasExp) {
                    // two decimal points or dec in exponent, strips off second point and later
                    try {
                        return Float.parseFloat(String.valueOf(str, begin, i - begin));
                    } catch (Exception ignored){
                        return 0f;
                    }
                }
                hasDecPoint = true;
            } else if (ith == 'e' || ith == 'E') {
                if (hasExp) {
                    // two E's, strips off the second E and later
                    try {
                        return Float.parseFloat(String.valueOf(str, begin, i - begin));
                    } catch (Exception ignored){
                        return 0f;
                    }
                }
                if (!foundDigit) {
                    // strips off E and later
                    try {
                        return Float.parseFloat(String.valueOf(str, begin, i - begin));
                    } catch (Exception ignored){
                        return 0f;
                    }
                }
                hasExp = true;
                allowSigns = true;
            } else if (ith == '+' || ith == '-') {
                if (!allowSigns) {
                    try {
                        return Float.parseFloat(String.valueOf(str, begin, i - begin));
                    } catch (Exception ignored){
                        return 0f;
                    }
                }
                allowSigns = false;
                foundDigit = false; // we need a digit after the E
            } else {
                try {
                    return Float.parseFloat(String.valueOf(str, begin, i - begin));
                } catch (Exception ignored){
                    return 0f;
                }
            }
            i++;
        }
        if (i <= end) {
            char ith = str[i];
            if (ith >= '0' && ith <= '9') {
                // no type qualifier, OK, use this last char
                try {
                    return Float.parseFloat(
                            String.valueOf(str, begin, i + 1 - begin));
                } catch (Exception ignored){
                    return 0f;
                }
            }
            if (ith == 'e' || ith == 'E') {
                // can't have an E at the last char, strip it off (and later)
                try {
                    return Float.parseFloat(String.valueOf(str, begin, i - begin));
                } catch (Exception ignored){
                    return 0f;
                }
            }
            if (ith == '.') {
                if (hasDecPoint || hasExp) {
                    // two decimal points or dec in exponent, strip off second point and later
                    try {
                        return Float.parseFloat(String.valueOf(str, begin, i - begin));
                    } catch (Exception ignored){
                        return 0f;
                    }
                }
                // single trailing decimal point after non-exponent is ok
                try {
                    return Float.parseFloat(String.valueOf(str, begin, (foundDigit ? i + 1 : i) - begin));
                } catch (Exception ignored){
                    return 0f;
                }
            }
            // last character is out of usable area
            try {
                return Float.parseFloat(String.valueOf(str, begin, i - begin));
            } catch (Exception ignored){
                return 0f;
            }
        }
        // allowSigns is true iff the val ends in 'E'
        // check foundDigit to make sure weird stuff like '.' and '1E-' doesn't pass
        if(!allowSigns && foundDigit){
            try {
                return Float.parseFloat(String.valueOf(str, begin, i - begin));
            } catch (Exception ignored){
                return 0f;
            }
        }
        return 0f;
    }

    /**
     * Converts the given {@code number} to this Base as unsigned, returning a new String.
     * This always uses the same number of chars in any String it returns, as long as the Base is the same.
     *
     * @param number any char
     * @return a new String containing {@code number} in the radix this specifies.
     */
    public String unsigned(char number) {
        final int len = length2Byte - 1;
        for (int i = 0; i <= len; i++) {
            int quotient = number / base;
            progress.setCharAt(len - i, toEncoded[(number & 0xFFFF) - quotient * base]);
            number = (char) quotient;
        }
        return progress.substring(0, length2Byte);
    }

    /**
     * Converts the given {@code number} to this Base as unsigned, appending the result to
     * {@code builder}.
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any char
     * @return {@code builder}, with the encoded {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendUnsigned(T builder, char number) {
        final int len = length2Byte - 1;
        for (int i = 0; i <= len; i++) {
            int quotient = number / base;
            progress.setCharAt(len - i, toEncoded[(number & 0xFFFF) - quotient * base]);
            number = (char) quotient;
        }
        try{
            builder.append(progress, 0, length2Byte);
        } catch (IOException ignored) {
        }
        return builder;
    }

    /**
     * Converts the given {@code number} to this Base as signed, returning a new String.
     * This can vary in how many chars it uses, since it does not show leading zeroes and may use a {@code -} sign.
     *
     * @param number any char
     * @return a new String containing {@code number} in the radix this specifies.
     */
    public String signed(char number) {
        int run = length8Byte;
        for (; ; run--) {
            progress.setCharAt(run, toEncoded[number % base]);
            if ((number /= base) == 0)
                break;
        }
        return progress.substring(run, length8Byte + 1);
    }

    /**
     * Converts the given {@code number} to this Base as signed, appending the result to
     * {@code builder}. This can vary in how many chars it uses, since it does not show leading zeroes and may use a
     * {@code -} sign.
     *
     * @param builder a non-null StringBuilder that will be modified (appended to)
     * @param number  any char
     * @return {@code builder}, with the encoded {@code number} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendSigned(T builder, char number) {
        int run = length8Byte;
        for (; ; run--) {
            progress.setCharAt(run, toEncoded[number % base]);
            if ((number /= base) == 0)
                break;
        }
        try {
            builder.append(progress, run, length8Byte + 1);
        } catch (IOException ignored) {
        }
        return builder;
    }

    /**
     * Reads in a CharSequence containing only the digits present in this Base, with an optional sign at the
     * start, and returns the char they represent, or 0 if nothing could be read.  The leading sign can be the
     * {@link #positiveSign} or {@link #negativeSign} if present; these are almost always '+' and '-'.
     * Note that chars are unsigned 16-bit numbers by default, so even having a sign runs counter to the normal
     * behavior; {@link #unsigned(char)} behaves as Java expects it, while {@link #signed(char)} is the anomaly.
     * This means chars are always in the 0 to 65535 range, so if you give this a String representing a negative number,
     * it treats it like a negative short and effectively casts it to char.
     * <br>
     * Should be fairly close to Java 8's Integer.parseUnsignedInt method, which doesn't exist for chars.
     * This doesn't throw on invalid input, though, instead returning 0 if the first char is not a valid digit, or
     * stopping the parse process early if an invalid digit is read before end is reached. If the parse is stopped
     * early, this behaves as you would expect for a number with fewer digits, and simply doesn't fill the larger places.
     *
     * @param cs a CharSequence, such as a String, containing only the digits in this Base and/or an optional initial sign (usually + or -)
     * @return the char that cs represents
     */
    public char readChar(final CharSequence cs) {
        return readChar(cs, 0, cs == null ? 0 : cs.length());
    }

    /**
     * Reads in a CharSequence containing only the digits present in this Base, with an optional sign at the
     * start, and returns the char they represent, or 0 if nothing could be read.  The leading sign can be the
     * {@link #positiveSign} or {@link #negativeSign} if present; these are almost always '+' and '-'.
     * Note that chars are unsigned 16-bit numbers by default, so even having a sign runs counter to the normal
     * behavior; {@link #unsigned(char)} behaves as Java expects it, while {@link #signed(char)} is the anomaly.
     * This means chars are always in the 0 to 65535 range, so if you give this a String representing a negative number,
     * it treats it like a negative short and effectively casts it to char.
     * <br>
     * Should be fairly close to Java 8's Integer.parseUnsignedInt method, which doesn't exist for chars.
     * This doesn't throw on invalid input, though, instead returning 0 if the first char is not a valid digit, or
     * stopping the parse process early if an invalid digit is read before end is reached. If the parse is stopped
     * early, this behaves as you would expect for a number with fewer digits, and simply doesn't fill the larger places.
     *
     * @param cs    a CharSequence, such as a String, containing only the digits in this Base and/or an optional initial sign (usually + or -)
     * @param start the (inclusive) first character position in cs to read
     * @param end   the (exclusive) last character position in cs to read (this after reading enough chars to represent the largest possible value)
     * @return the char that cs represents
     */
    public char readChar(final CharSequence cs, final int start, int end) {
        int len, h, lim;
        if (start < 0 || end <= 0 || end - start <= 0 || (len = cs.length()) - start <= 0 || end > len)
            return 0;
        char c = cs.charAt(start);
        if (c == negativeSign) {
            len = -1;
            h = 0;
            lim = length2Byte + 1;
        } else if (c == positiveSign) {
            len = 1;
            h = 0;
            lim = length2Byte + 1;
        } else if ((h = fromEncoded[c & 127]) < 0)
            return 0;
        else {
            len = 1;
            lim = length2Byte;
        }
        char data = (char) h;
        for (int i = start + 1; i < end && i < start + lim; i++) {
            if ((h = fromEncoded[cs.charAt(i) & 127]) < 0)
                return (char) (data * len);
            data *= base;
            data += h;
        }
        return (char) (data * len);
    }

    /**
     * Reads in a char array containing only the digits present in this Base, with an optional sign at the
     * start, and returns the char they represent, or 0 if nothing could be read.  The leading sign can be the
     * {@link #positiveSign} or {@link #negativeSign} if present; these are almost always '+' and '-'.
     * Note that chars are unsigned 16-bit numbers by default, so even having a sign runs counter to the normal
     * behavior; {@link #unsigned(char)} behaves as Java expects it, while {@link #signed(char)} is the anomaly.
     * This means chars are always in the 0 to 65535 range, so if you give this a String representing a negative number,
     * it treats it like a negative short and effectively casts it to char.
     * <br>
     * Should be fairly close to Java 8's Integer.parseUnsignedInt method, which doesn't exist for chars.
     * This doesn't throw on invalid input, though, instead returning 0 if the first char is not a valid digit, or
     * stopping the parse process early if an invalid digit is read before end is reached. If the parse is stopped
     * early, this behaves as you would expect for a number with fewer digits, and simply doesn't fill the larger places.
     *
     * @param cs    a char array containing only the digits in this Base and/or an optional initial sign (usually + or -)
     * @param start the (inclusive) first character position in cs to read
     * @param end   the (exclusive) last character position in cs to read (this after reading enough chars to represent the largest possible value)
     * @return the char that cs represents
     */
    public char readChar(final char[] cs, final int start, int end) {
        int len, h, lim;
        if (start < 0 || end <= 0 || end - start <= 0 || cs == null || (len = cs.length) - start <= 0 || end > len)
            return 0;
        char c = cs[start];
        if (c == negativeSign) {
            len = -1;
            h = 0;
            lim = length2Byte + 1;
        } else if (c == positiveSign) {
            len = 1;
            h = 0;
            lim = length2Byte + 1;
        } else if ((h = fromEncoded[c & 127]) < 0)
            return 0;
        else {
            len = 1;
            lim = length2Byte;
        }
        char data = (char) h;
        for (int i = start + 1; i < end && i < start + lim; i++) {
            if ((h = fromEncoded[cs[i] & 127]) < 0)
                return (char) (data * len);
            data *= base;
            data += h;
        }
        return (char) (data * len);
    }

    /**
     * Given a String containing numbers in this Base, separated by instances of delimiter, returns those numbers as a
     * long array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     *
     * @param source     a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param delimiter  the String that separates numbers in the source
     * @param startIndex the first index, inclusive, in source to split from
     * @param endIndex   the last index, exclusive, in source to split from
     * @return a long array of the numbers found in source
     */
    public long[] longSplit(String source, String delimiter, int startIndex, int endIndex) {
        if (source == null || delimiter == null || delimiter.isEmpty() || endIndex <= startIndex || startIndex < 0 || startIndex >= source.length())
            return new long[0];
        int amount = count(source, delimiter, startIndex, endIndex);
        if (amount <= 0)
            return new long[]{readLong(source, startIndex, endIndex)};
        long[] splat = new long[amount + 1];
        int dl = delimiter.length(), idx = startIndex - dl, idx2;
        for (int i = 0; i < amount; i++) {
            splat[i] = readLong(source, idx + dl, idx = source.indexOf(delimiter, idx + dl));
        }
        if ((idx2 = source.indexOf(delimiter, idx + dl)) < 0 || idx2 >= endIndex) {
            splat[amount] = readLong(source, idx + dl, Math.min(source.length(), endIndex));
        } else {
            splat[amount] = readLong(source, idx + dl, idx2);
        }
        return splat;
    }

    /**
     * Given a String containing numbers in this Base, separated by instances of delimiter, returns those numbers as a
     * long array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     *
     * @param source    a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param delimiter the String that separates numbers in the source
     * @return a long array of the numbers found in source
     */
    public long[] longSplit(String source, String delimiter) {
        return longSplit(source, delimiter, 0, source == null ? 0 : source.length());
    }

    /**
     * Given a String containing numbers in this Base, separated by instances of delimiter, returns those numbers as an
     * int array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     *
     * @param source     a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param delimiter  the String that separates numbers in the source
     * @param startIndex the first index, inclusive, in source to split from
     * @param endIndex   the last index, exclusive, in source to split from
     * @return an int array of the numbers found in source
     */
    public int[] intSplit(String source, String delimiter, int startIndex, int endIndex) {
        if (source == null || delimiter == null || delimiter.isEmpty() || endIndex <= startIndex || startIndex < 0 || startIndex >= source.length())
            return new int[0];
        int amount = count(source, delimiter, startIndex, endIndex);
        if (amount <= 0)
            return new int[]{readInt(source, startIndex, endIndex)};
        int[] splat = new int[amount + 1];
        int dl = delimiter.length(), idx = startIndex - dl, idx2;
        for (int i = 0; i < amount; i++) {
            splat[i] = readInt(source, idx + dl, idx = source.indexOf(delimiter, idx + dl));
        }
        if ((idx2 = source.indexOf(delimiter, idx + dl)) < 0 || idx2 >= endIndex) {
            splat[amount] = readInt(source, idx + dl, Math.min(source.length(), endIndex));
        } else {
            splat[amount] = readInt(source, idx + dl, idx2);
        }
        return splat;
    }

    /**
     * Given a String containing numbers in this Base, separated by instances of delimiter, returns those numbers as an
     * int array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     *
     * @param source    a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param delimiter the String that separates numbers in the source
     * @return an int array of the numbers found in source
     */
    public int[] intSplit(String source, String delimiter) {
        return intSplit(source, delimiter, 0, source == null ? 0 : source.length());
    }

    /**
     * Given a String containing numbers in this Base, separated by instances of delimiter, returns those numbers as a
     * short array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     *
     * @param source     a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param delimiter  the String that separates numbers in the source
     * @param startIndex the first index, inclusive, in source to split from
     * @param endIndex   the last index, exclusive, in source to split from
     * @return a short array of the numbers found in source
     */
    public short[] shortSplit(String source, String delimiter, int startIndex, int endIndex) {
        if (source == null || delimiter == null || delimiter.isEmpty() || endIndex <= startIndex || startIndex < 0 || startIndex >= source.length())
            return new short[0];
        int amount = count(source, delimiter, startIndex, endIndex);
        if (amount <= 0)
            return new short[]{readShort(source, startIndex, endIndex)};
        short[] splat = new short[amount + 1];
        int dl = delimiter.length(), idx = startIndex - dl, idx2;
        for (int i = 0; i < amount; i++) {
            splat[i] = readShort(source, idx + dl, idx = source.indexOf(delimiter, idx + dl));
        }
        if ((idx2 = source.indexOf(delimiter, idx + dl)) < 0 || idx2 >= endIndex) {
            splat[amount] = readShort(source, idx + dl, Math.min(source.length(), endIndex));
        } else {
            splat[amount] = readShort(source, idx + dl, idx2);
        }
        return splat;
    }

    /**
     * Given a String containing numbers in this Base, separated by instances of delimiter, returns those numbers as a
     * short array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     *
     * @param source    a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param delimiter the String that separates numbers in the source
     * @return a short array of the numbers found in source
     */
    public short[] shortSplit(String source, String delimiter) {
        return shortSplit(source, delimiter, 0, source == null ? 0 : source.length());
    }

    /**
     * Given a String containing numbers in this Base, separated by instances of delimiter, returns those numbers as a
     * byte array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     *
     * @param source     a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param delimiter  the String that separates numbers in the source
     * @param startIndex the first index, inclusive, in source to split from
     * @param endIndex   the last index, exclusive, in source to split from
     * @return a byte array of the numbers found in source
     */
    public byte[] byteSplit(String source, String delimiter, int startIndex, int endIndex) {
        if (source == null || delimiter == null || delimiter.isEmpty() || endIndex <= startIndex || startIndex < 0 || startIndex >= source.length())
            return new byte[0];
        int amount = count(source, delimiter, startIndex, endIndex);
        if (amount <= 0)
            return new byte[]{readByte(source, startIndex, endIndex)};
        byte[] splat = new byte[amount + 1];
        int dl = delimiter.length(), idx = startIndex - dl, idx2;
        for (int i = 0; i < amount; i++) {
            splat[i] = readByte(source, idx + dl, idx = source.indexOf(delimiter, idx + dl));
        }
        if ((idx2 = source.indexOf(delimiter, idx + dl)) < 0 || idx2 >= endIndex) {
            splat[amount] = readByte(source, idx + dl, Math.min(source.length(), endIndex));
        } else {
            splat[amount] = readByte(source, idx + dl, idx2);
        }
        return splat;
    }

    /**
     * Given a String containing numbers in this Base, separated by instances of delimiter, returns those numbers as a
     * byte array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     *
     * @param source    a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param delimiter the String that separates numbers in the source
     * @return a byte array of the numbers found in source
     */
    public byte[] byteSplit(String source, String delimiter) {
        return byteSplit(source, delimiter, 0, source == null ? 0 : source.length());
    }

    /**
     * Given a String containing numbers in this Base, separated by instances of delimiter, returns those numbers as a
     * char array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     *
     * @param source     a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param delimiter  the String that separates numbers in the source
     * @param startIndex the first index, inclusive, in source to split from
     * @param endIndex   the last index, exclusive, in source to split from
     * @return a char array of the numbers found in source
     */
    public char[] charSplit(String source, String delimiter, int startIndex, int endIndex) {
        if (source == null || delimiter == null || delimiter.isEmpty() || endIndex <= startIndex || startIndex < 0 || startIndex >= source.length())
            return new char[0];
        int amount = count(source, delimiter, startIndex, endIndex);
        if (amount <= 0)
            return new char[]{readChar(source, startIndex, endIndex)};
        char[] splat = new char[amount + 1];
        int dl = delimiter.length(), idx = startIndex - dl, idx2;
        for (int i = 0; i < amount; i++) {
            splat[i] = readChar(source, idx + dl, idx = source.indexOf(delimiter, idx + dl));
        }
        if ((idx2 = source.indexOf(delimiter, idx + dl)) < 0 || idx2 >= endIndex) {
            splat[amount] = readChar(source, idx + dl, Math.min(source.length(), endIndex));
        } else {
            splat[amount] = readChar(source, idx + dl, idx2);
        }
        return splat;
    }

    /**
     * Given a String containing numbers in this Base, separated by instances of delimiter, returns those numbers as a
     * char array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     *
     * @param source    a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param delimiter the String that separates numbers in the source
     * @return a char array of the numbers found in source
     */
    public char[] charSplit(String source, String delimiter) {
        return charSplit(source, delimiter, 0, source == null ? 0 : source.length());
    }

    /**
     * Given a String containing numbers in this Base, separated by instances of delimiter, returns those numbers as a
     * double array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     * This can read in doubles produced by this Base using {@link #signed(double)} or {@link #unsigned(double)}, but
     * not {@link #decimal(double)}, {@link #scientific(double)}, {@link #general(double)}, or {@link #friendly(double)}.
     *
     * @param source     a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param delimiter  the String that separates numbers in the source
     * @param startIndex the first index, inclusive, in source to split from
     * @param endIndex   the last index, exclusive, in source to split from
     * @return a double array of the numbers found in source
     */
    public double[] doubleSplitExact(String source, String delimiter, int startIndex, int endIndex) {
        if (delimiter.isEmpty() || endIndex <= startIndex || startIndex < 0 || startIndex >= source.length())
            return new double[0];
        int amount = count(source, delimiter, startIndex, endIndex);
        if (amount <= 0)
            return new double[]{readDoubleExact(source, startIndex, endIndex)};
        double[] splat = new double[amount + 1];
        int dl = delimiter.length(), idx = startIndex - dl, idx2;
        for (int i = 0; i < amount; i++) {
            splat[i] = readDoubleExact(source, idx + dl, idx = source.indexOf(delimiter, idx + dl));
        }
        if ((idx2 = source.indexOf(delimiter, idx + dl)) < 0 || idx2 >= endIndex) {
            splat[amount] = readDoubleExact(source, idx + dl, Math.min(source.length(), endIndex));
        } else {
            splat[amount] = readDoubleExact(source, idx + dl, idx2);
        }
        return splat;
    }

    /**
     * Given a String containing numbers in this Base, separated by instances of delimiter, returns those numbers as a
     * double array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     * This can read in doubles produced by this Base using {@link #signed(double)} or {@link #unsigned(double)}, but
     * not {@link #decimal(double)}, {@link #scientific(double)}, {@link #general(double)}, or {@link #friendly(double)}.
     *
     * @param source    a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param delimiter the String that separates numbers in the source
     * @return a double array of the numbers found in source
     */
    public double[] doubleSplitExact(String source, String delimiter) {
        return doubleSplitExact(source, delimiter, 0, source == null ? 0 : source.length());
    }

    /**
     * Given a String containing numbers in this Base, separated by instances of delimiter, returns those numbers as a
     * double array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     * This can read in doubles produced by any Base using {@link #decimal(double)}, {@link #scientific(double)},
     * {@link #general(double)}, or {@link #friendly(double)}, but not {@link #signed(double)} or {@link #unsigned(double)}.
     *
     * @param source     a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param delimiter  the String that separates numbers in the source
     * @param startIndex the first index, inclusive, in source to split from
     * @param endIndex   the last index, exclusive, in source to split from
     * @return a double array of the numbers found in source
     */
    public double[] doubleSplit(String source, String delimiter, int startIndex, int endIndex) {
        if (source == null || delimiter == null || delimiter.isEmpty() || endIndex <= startIndex || startIndex < 0 || startIndex >= source.length())
            return new double[0];
        int amount = count(source, delimiter, startIndex, endIndex);
        if (amount <= 0)
            return new double[]{readDouble(source, startIndex, endIndex)};
        double[] splat = new double[amount + 1];
        int dl = delimiter.length(), idx = startIndex - dl, idx2;
        for (int i = 0; i < amount; i++) {
            splat[i] = readDouble(source, idx + dl, idx = source.indexOf(delimiter, idx + dl));
        }
        if ((idx2 = source.indexOf(delimiter, idx + dl)) < 0 || idx2 >= endIndex) {
            splat[amount] = readDouble(source, idx + dl, Math.min(source.length(), endIndex));
        } else {
            splat[amount] = readDouble(source, idx + dl, idx2);
        }
        return splat;
    }

    /**
     * Given a String containing numbers in this Base, separated by instances of delimiter, returns those numbers as a
     * double array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     * This can read in doubles produced by any Base using {@link #decimal(double)}, {@link #scientific(double)},
     * {@link #general(double)}, or {@link #friendly(double)}, but not {@link #signed(double)} or {@link #unsigned(double)}.
     *
     * @param source    a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param delimiter the String that separates numbers in the source
     * @return a double array of the numbers found in source
     */
    public double[] doubleSplit(String source, String delimiter) {
        return doubleSplit(source, delimiter, 0, source == null ? 0 : source.length());
    }

    /**
     * Given a String containing numbers in this Base, separated by instances of delimiter, returns those numbers as a
     * float array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     * This can read in floats produced by this Base using {@link #signed(float)} or {@link #unsigned(float)}, but
     * not {@link #decimal(float)}, {@link #scientific(float)}, {@link #general(float)}, or {@link #friendly(float)}.
     *
     * @param source     a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param delimiter  the String that separates numbers in the source
     * @param startIndex the first index, inclusive, in source to split from
     * @param endIndex   the last index, exclusive, in source to split from
     * @return a float array of the numbers found in source
     */
    public float[] floatSplitExact(String source, String delimiter, int startIndex, int endIndex) {
        if (delimiter.isEmpty() || endIndex <= startIndex || startIndex < 0 || startIndex >= source.length())
            return new float[0];
        int amount = count(source, delimiter, startIndex, endIndex);
        if (amount <= 0)
            return new float[]{readFloatExact(source, startIndex, endIndex)};
        float[] splat = new float[amount + 1];
        int dl = delimiter.length(), idx = startIndex - dl, idx2;
        for (int i = 0; i < amount; i++) {
            splat[i] = readFloatExact(source, idx + dl, idx = source.indexOf(delimiter, idx + dl));
        }
        if ((idx2 = source.indexOf(delimiter, idx + dl)) < 0 || idx2 >= endIndex) {
            splat[amount] = readFloatExact(source, idx + dl, Math.min(source.length(), endIndex));
        } else {
            splat[amount] = readFloatExact(source, idx + dl, idx2);
        }
        return splat;
    }

    /**
     * Given a String containing numbers in this Base, separated by instances of delimiter, returns those numbers as a
     * float array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     * This can read in floats produced by this Base using {@link #signed(float)} or {@link #unsigned(float)}, but
     * not {@link #decimal(float)}, {@link #scientific(float)}, {@link #general(float)}, or {@link #friendly(float)}.
     *
     * @param source    a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param delimiter the String that separates numbers in the source
     * @return a float array of the numbers found in source
     */
    public float[] floatSplitExact(String source, String delimiter) {
        return floatSplitExact(source, delimiter, 0, source == null ? 0 : source.length());
    }

    /**
     * Given a String containing numbers in this Base, separated by instances of delimiter, returns those numbers as a
     * float array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     * This can read in floats produced by any Base using {@link #decimal(float)}, {@link #scientific(float)},
     * {@link #general(float)}, or {@link #friendly(float)}, but not {@link #signed(float)} or {@link #unsigned(float)}.
     *
     * @param source     a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param delimiter  the String that separates numbers in the source
     * @param startIndex the first index, inclusive, in source to split from
     * @param endIndex   the last index, exclusive, in source to split from
     * @return a float array of the numbers found in source
     */
    public float[] floatSplit(String source, String delimiter, int startIndex, int endIndex) {
        if (source == null || delimiter == null || delimiter.isEmpty() || endIndex <= startIndex || startIndex < 0 || startIndex >= source.length())
            return new float[0];
        int amount = count(source, delimiter, startIndex, endIndex);
        if (amount <= 0)
            return new float[]{readFloat(source, startIndex, endIndex)};
        float[] splat = new float[amount + 1];
        int dl = delimiter.length(), idx = startIndex - dl, idx2;
        for (int i = 0; i < amount; i++) {
            splat[i] = readFloat(source, idx + dl, idx = source.indexOf(delimiter, idx + dl));
        }
        if ((idx2 = source.indexOf(delimiter, idx + dl)) < 0 || idx2 >= endIndex) {
            splat[amount] = readFloat(source, idx + dl, Math.min(source.length(), endIndex));
        } else {
            splat[amount] = readFloat(source, idx + dl, idx2);
        }
        return splat;
    }

    /**
     * Given a String containing numbers in this Base, separated by instances of delimiter, returns those numbers as a
     * float array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     * This can read in floats produced by any Base using {@link #decimal(float)}, {@link #scientific(float)},
     * {@link #general(float)}, or {@link #friendly(float)}, but not {@link #signed(float)} or {@link #unsigned(float)}.
     *
     * @param source    a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param delimiter the String that separates numbers in the source
     * @return a float array of the numbers found in source
     */
    public float[] floatSplit(String source, String delimiter) {
        return floatSplit(source, delimiter, 0, source == null ? 0 : source.length());
    }

    /**
     * Given a long array and a delimiter to separate the items of that array, produces a String containing all longs
     * from elements, in this Base, separated by delimiter.
     *
     * @param delimiter the separator to put between numbers
     * @param elements  a long array; if null, this returns an empty String
     * @return a String containing all numbers in elements, written in this Base, separated by delimiter
     */
    public String join(CharSequence delimiter, long[] elements) {
        if (elements == null || elements.length == 0)
            return "";
        StringBuilder sb = new StringBuilder(elements.length << 3);
        appendSigned(sb, elements[0]);
        for (int i = 1; i < elements.length; i++) {
            sb.append(delimiter);
            appendSigned(sb, elements[i]);
        }
        return sb.toString();
    }

    /**
     * Given a long array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all longs from elements, in this Base, separated by delimiter.
     * This accepts any types for {@code sb} that are both CharSequence and Appendable, such as {@link StringBuilder},
     * {@link StringBuffer}, and {@link java.nio.CharBuffer}.
     *
     * @param sb        the StringBuilder (or similar) to append to; if null, this returns null
     * @param delimiter the separator to put between numbers
     * @param elements  a long array; if null, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoined(T sb, CharSequence delimiter, long[] elements) {
        if (sb == null || elements == null || elements.length == 0)
            return sb;
        appendSigned(sb, elements[0]);
        try {
            for (int i = 1; i < elements.length; i++) {
                sb.append(delimiter);
                appendSigned(sb, elements[i]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given an int array and a delimiter to separate the items of that array, produces a String containing all ints
     * from elements, in this Base, separated by delimiter.
     *
     * @param delimiter the separator to put between numbers
     * @param elements  an int array; if null, this returns an empty String
     * @return a String containing all numbers in elements, written in this Base, separated by delimiter
     */
    public String join(CharSequence delimiter, int[] elements) {
        if (elements == null || elements.length == 0)
            return "";
        StringBuilder sb = new StringBuilder(elements.length << 3);
        appendSigned(sb, elements[0]);
        for (int i = 1; i < elements.length; i++) {
            sb.append(delimiter);
            appendSigned(sb, elements[i]);
        }
        return sb.toString();
    }

    /**
     * Given an int array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all ints from elements, in this Base, separated by delimiter. This also accepts
     * {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb        the StringBuilder (or similar) to append to; if null, this returns null
     * @param delimiter the separator to put between numbers
     * @param elements  an int array; if null, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoined(T sb, CharSequence delimiter, int[] elements) {
        if (sb == null || elements == null || elements.length == 0)
            return sb;
        appendSigned(sb, elements[0]);
        try {
            for (int i = 1; i < elements.length; i++) {
                sb.append(delimiter);
                appendSigned(sb, elements[i]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a short array and a delimiter to separate the items of that array, produces a String containing all shorts
     * from elements, in this Base, separated by delimiter.
     *
     * @param delimiter the separator to put between numbers
     * @param elements  a short array; if null, this returns an empty String
     * @return a String containing all numbers in elements, written in this Base, separated by delimiter
     */
    public String join(CharSequence delimiter, short[] elements) {
        if (elements == null || elements.length == 0)
            return "";
        StringBuilder sb = new StringBuilder(elements.length << 3);
        appendSigned(sb, elements[0]);
        for (int i = 1; i < elements.length; i++) {
            sb.append(delimiter);
            appendSigned(sb, elements[i]);
        }
        return sb.toString();
    }

    /**
     * Given a short array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all shorts from elements, in this Base, separated by delimiter. This also accepts
     * {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb        the StringBuilder (or similar) to append to; if null, this returns null
     * @param delimiter the separator to put between numbers
     * @param elements  a short array; if null, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoined(T sb, CharSequence delimiter, short[] elements) {
        if (sb == null || elements == null || elements.length == 0)
            return sb;
        appendSigned(sb, elements[0]);
        try {
            for (int i = 1; i < elements.length; i++) {
                sb.append(delimiter);
                appendSigned(sb, elements[i]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a byte array and a delimiter to separate the items of that array, produces a String containing all bytes
     * from elements, in this Base, separated by delimiter.
     *
     * @param delimiter the separator to put between numbers
     * @param elements  a byte array; if null, this returns an empty String
     * @return a String containing all numbers in elements, written in this Base, separated by delimiter
     */
    public String join(CharSequence delimiter, byte[] elements) {
        if (elements == null || elements.length == 0)
            return "";
        StringBuilder sb = new StringBuilder(elements.length << 3);
        appendSigned(sb, elements[0]);
        for (int i = 1; i < elements.length; i++) {
            sb.append(delimiter);
            appendSigned(sb, elements[i]);
        }
        return sb.toString();
    }

    /**
     * Given a byte array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all bytes from elements, in this Base, separated by delimiter. This also accepts
     * {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb        the StringBuilder (or similar) to append to; if null, this returns null
     * @param delimiter the separator to put between numbers
     * @param elements  a byte array; if null, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoined(T sb, CharSequence delimiter, byte[] elements) {
        if (sb == null || elements == null || elements.length == 0)
            return sb;
        appendSigned(sb, elements[0]);
        try {
            for (int i = 1; i < elements.length; i++) {
                sb.append(delimiter);
                appendSigned(sb, elements[i]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a char array and a delimiter to separate the items of that array, produces a String containing all chars
     * (as numbers) from elements, in this Base, separated by delimiter.
     *
     * @param delimiter the separator to put between numbers
     * @param elements  a char array; if null, this returns an empty String
     * @return a String containing all numbers in elements, written in this Base, separated by delimiter
     */
    public String join(CharSequence delimiter, char[] elements) {
        if (elements == null || elements.length == 0)
            return "";
        StringBuilder sb = new StringBuilder(elements.length << 3);
        appendSigned(sb, elements[0]);
        for (int i = 1; i < elements.length; i++) {
            sb.append(delimiter);
            appendSigned(sb, elements[i]);
        }
        return sb.toString();
    }

    /**
     * Given a char array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all chars from elements, in this Base, separated by delimiter.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb        the StringBuilder (or similar) to append to; if null, this returns null
     * @param delimiter the separator to put between numbers
     * @param elements  a char array; if null, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoined(T sb, CharSequence delimiter, char[] elements) {
        if (sb == null || elements == null || elements.length == 0)
            return sb;
        appendSigned(sb, elements[0]);
        try {
            for (int i = 1; i < elements.length; i++) {
                sb.append(delimiter);
                appendSigned(sb, elements[i]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a double array and a delimiter to separate the items of that array, produces a String containing all doubles
     * from elements, in this Base, separated by delimiter. This uses {@link #appendSigned(CharSequence, double)},
     * which means this does not produce human-readable numbers.
     *
     * @param delimiter the separator to put between numbers
     * @param elements  a double array; if null, this returns an empty String
     * @return a String containing all numbers in elements, written in this Base, separated by delimiter
     */
    public String joinExact(CharSequence delimiter, double[] elements) {
        if (elements == null || elements.length == 0)
            return "";
        StringBuilder sb = new StringBuilder(elements.length << 3);
        appendSigned(sb, elements[0]);
        for (int i = 1; i < elements.length; i++) {
            sb.append(delimiter);
            appendSigned(sb, elements[i]);
        }
        return sb.toString();
    }

    /**
     * Given a double array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all doubles from elements, in this Base, separated by delimiter. This uses
     * {@link #appendSigned(CharSequence, double)}, which means this does not produce human-readable numbers.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb        the StringBuilder (or similar) to append to; if null, this returns null
     * @param delimiter the separator to put between numbers
     * @param elements  a double array; if null, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoinedExact(T sb, CharSequence delimiter, double[] elements) {
        if (sb == null || elements == null || elements.length == 0)
            return sb;
        appendSigned(sb, elements[0]);
        try {
            for (int i = 1; i < elements.length; i++) {
                sb.append(delimiter);
                appendSigned(sb, elements[i]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a float array and a delimiter to separate the items of that array, produces a String containing all floats
     * from elements, in this Base, separated by delimiter. This uses {@link #appendSigned(CharSequence, float)},
     * which means this does not produce human-readable numbers.
     *
     * @param delimiter the separator to put between numbers
     * @param elements  a float array; if null, this returns an empty String
     * @return a String containing all numbers in elements, written in this Base, separated by delimiter
     */
    public String joinExact(CharSequence delimiter, float[] elements) {
        if (elements == null || elements.length == 0)
            return "";
        StringBuilder sb = new StringBuilder(elements.length << 3);
        appendSigned(sb, elements[0]);
        for (int i = 1; i < elements.length; i++) {
            sb.append(delimiter);
            appendSigned(sb, elements[i]);
        }
        return sb.toString();
    }

    /**
     * Given a float array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all floats from elements, in this Base, separated by delimiter. This uses
     * {@link #appendSigned(CharSequence, float)}, which means this does not produce human-readable numbers.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb        the StringBuilder (or similar) to append to; if null, this returns null
     * @param delimiter the separator to put between numbers
     * @param elements  a float array; if null, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoinedExact(T sb, CharSequence delimiter, float[] elements) {
        if (sb == null || elements == null || elements.length == 0)
            return sb;
        appendSigned(sb, elements[0]);
        try {
            for (int i = 1; i < elements.length; i++) {
                sb.append(delimiter);
                appendSigned(sb, elements[i]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a double array and a delimiter to separate the items of that array, produces a String containing all doubles
     * from elements, in this Base, separated by delimiter. This uses {@link #appendGeneral(CharSequence, double)},
     * which means this always uses base-10, and may use decimal or scientific notation.
     *
     * @param delimiter the separator to put between numbers
     * @param elements  a double array; if null, this returns an empty String
     * @return a String containing all numbers in elements, written in base-10 decimal or scientific notation, separated by delimiter
     */
    public String join(CharSequence delimiter, double[] elements) {
        if (elements == null || elements.length == 0)
            return "";
        StringBuilder sb = new StringBuilder(elements.length << 3);
        appendGeneral(sb, elements[0]);
        for (int i = 1; i < elements.length; i++) {
            sb.append(delimiter);
            appendGeneral(sb, elements[i]);
        }
        return sb.toString();
    }

    /**
     * Given a double array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all doubles from elements, in this Base, separated by delimiter. This uses
     * {@link #appendGeneral(CharSequence, double)}, which means this always uses base-10, and may use decimal or
     * scientific notation.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb        the StringBuilder (or similar) to append to; if null, this returns null
     * @param delimiter the separator to put between numbers
     * @param elements  a double array; if null, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoined(T sb, CharSequence delimiter, double[] elements) {
        if (sb == null || elements == null || elements.length == 0)
            return sb;
        appendGeneral(sb, elements[0]);
        try {
            for (int i = 1; i < elements.length; i++) {
                sb.append(delimiter);
                appendGeneral(sb, elements[i]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a double array and a delimiter to separate the items of that array, produces a String containing all doubles
     * from elements, in this Base, separated by delimiter. This uses
     * {@link #appendDecimal(CharSequence, double, int)}, which means this always uses base-10 with decimal notation.
     *
     * @param delimiter the separator to put between numbers
     * @param lengthLimit an int that should be between 3 and 1000, used as the exact length for each appended number
     * @param elements  a double array; if null, this returns an empty String
     * @return a String containing all numbers in elements, written in base-10 decimal notation, separated by delimiter
     */
    public String joinDecimal(CharSequence delimiter, int lengthLimit, double[] elements) {
        if (elements == null || elements.length == 0)
            return "";
        StringBuilder sb = new StringBuilder(elements.length << 3);
        appendDecimal(sb, elements[0], lengthLimit);
        for (int i = 1; i < elements.length; i++) {
            sb.append(delimiter);
            appendDecimal(sb, elements[i], lengthLimit);
        }
        return sb.toString();
    }

    /**
     * Given a double array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all doubles from elements, in this Base, separated by delimiter. This uses
     * {@link #appendDecimal(CharSequence, double, int)}, which means this always uses base-10 with decimal notation.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb        the StringBuilder (or similar) to append to; if null, this returns null
     * @param delimiter the separator to put between numbers
     * @param lengthLimit an int that should be between 3 and 1000, used as the exact length for each appended number
     * @param elements  a double array; if null, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoinedDecimal(T sb, CharSequence delimiter, int lengthLimit, double[] elements) {
        if (sb == null || elements == null || elements.length == 0)
            return sb;
        appendDecimal(sb, elements[0], lengthLimit);
        try {
            for (int i = 1; i < elements.length; i++) {
                sb.append(delimiter);
                appendDecimal(sb, elements[i], lengthLimit);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a float array and a delimiter to separate the items of that array, produces a String containing all floats
     * from elements, in this Base, separated by delimiter. This uses {@link #appendGeneral(CharSequence, float)},
     * which means this always uses base-10, and may use decimal or scientific notation.
     *
     * @param delimiter the separator to put between numbers
     * @param elements  a float array; if null, this returns an empty String
     * @return a String containing all numbers in elements, written in base-10 decimal or scientific notation, separated by delimiter
     */
    public String join(CharSequence delimiter, float[] elements) {
        if (elements == null || elements.length == 0)
            return "";
        StringBuilder sb = new StringBuilder(elements.length << 3);
        appendGeneral(sb, elements[0]);
        for (int i = 1; i < elements.length; i++) {
            sb.append(delimiter);
            appendGeneral(sb, elements[i]);
        }
        return sb.toString();
    }

    /**
     * Given a float array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all floats from elements, in this Base, separated by delimiter. This uses
     * {@link #appendGeneral(CharSequence, float)}, which means this always uses base-10, and may use decimal or
     * scientific notation.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb        the StringBuilder (or similar) to append to; if null, this returns null
     * @param delimiter the separator to put between numbers
     * @param elements  a float array; if null, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoined(T sb, CharSequence delimiter, float[] elements) {
        if (sb == null || elements == null || elements.length == 0)
            return sb;
        appendGeneral(sb, elements[0]);
        try {
            for (int i = 1; i < elements.length; i++) {
                sb.append(delimiter);
                appendGeneral(sb, elements[i]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a float array and a delimiter to separate the items of that array, produces a String containing all floats
     * from elements, in this Base, separated by delimiter. This uses
     * {@link #appendDecimal(CharSequence, float, int)}, which means this always uses base-10 with decimal notation.
     *
     * @param delimiter the separator to put between numbers
     * @param lengthLimit an int that should be between 3 and 1000, used as the exact length for each appended number
     * @param elements  a float array; if null, this returns an empty String
     * @return a String containing all numbers in elements, written in base-10 decimal notation, separated by delimiter
     */
    public String joinDecimal(CharSequence delimiter, int lengthLimit, float[] elements) {
        if (elements == null || elements.length == 0)
            return "";
        StringBuilder sb = new StringBuilder(elements.length << 3);
        appendDecimal(sb, elements[0], lengthLimit);
        for (int i = 1; i < elements.length; i++) {
            sb.append(delimiter);
            appendDecimal(sb, elements[i], lengthLimit);
        }
        return sb.toString();
    }

    /**
     * Given a float array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all floats from elements, in this Base, separated by delimiter. This uses
     * {@link #appendDecimal(CharSequence, float, int)}, which means this always uses base-10 with decimal notation.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb        the StringBuilder (or similar) to append to; if null, this returns null
     * @param delimiter the separator to put between numbers
     * @param lengthLimit an int that should be between 3 and 1000, used as the exact length for each appended number
     * @param elements  a float array; if null, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoinedDecimal(T sb, CharSequence delimiter, int lengthLimit, float[] elements) {
        if (sb == null || elements == null || elements.length == 0)
            return sb;
        appendDecimal(sb, elements[0], lengthLimit);
        try {
            for (int i = 1; i < elements.length; i++) {
                sb.append(delimiter);
                appendDecimal(sb, elements[i], lengthLimit);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a long 2D array, a major delimiter to separate the inner arrays, a minor delimiter to separate the items in
     * each inner array, and a StringBuilder to append to, appends to the StringBuilder all longs from elements, in this
     * Base, separated by minor delimiter and then by major delimiter. For any non-null, non-empty elements, this will
     * append at least one major delimiter before it appends any items.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb             the StringBuilder (or similar) to append to; if null, this returns null
     * @param majorDelimiter the separator to put between arrays
     * @param minorDelimiter the separator to put between numbers
     * @param elements       a long 2D array; if null or empty, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoined2D(T sb, CharSequence majorDelimiter, CharSequence minorDelimiter, long[][] elements) {
        if(majorDelimiter == null || minorDelimiter == null ||
                majorDelimiter.equals(minorDelimiter) || majorDelimiter.length() <= 0 || minorDelimiter.length() <= 0)
            throw new IllegalArgumentException("The delimiters must be different, non-null, and non-empty.");
        if (sb == null || elements == null || elements.length == 0)
            return sb;
        try {
            for (int i = 0; i < elements.length; i++) {
                sb.append(majorDelimiter);
                appendJoined(sb, minorDelimiter, elements[i]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given an int 2D array, a major delimiter to separate the inner arrays, a minor delimiter to separate the items in
     * each inner array, and a StringBuilder to append to, appends to the StringBuilder all ints from elements, in this
     * Base, separated by minor delimiter and then by major delimiter. For any non-null, non-empty elements, this will
     * append at least one major delimiter before it appends any items.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb             the StringBuilder (or similar) to append to; if null, this returns null
     * @param majorDelimiter the separator to put between arrays
     * @param minorDelimiter the separator to put between numbers
     * @param elements       an int 2D array; if null or empty, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoined2D(T sb, CharSequence majorDelimiter, CharSequence minorDelimiter, int[][] elements) {
        if(majorDelimiter == null || minorDelimiter == null ||
                majorDelimiter.equals(minorDelimiter) || majorDelimiter.length() <= 0 || minorDelimiter.length() <= 0)
            throw new IllegalArgumentException("The delimiters must be different, non-null, and non-empty.");
        if (sb == null || elements == null || elements.length == 0)
            return sb;
        try {
            for (int i = 0; i < elements.length; i++) {
                sb.append(majorDelimiter);
                appendJoined(sb, minorDelimiter, elements[i]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a short 2D array, a major delimiter to separate the inner arrays, a minor delimiter to separate the items in
     * each inner array, and a StringBuilder to append to, appends to the StringBuilder all shorts from elements, in this
     * Base, separated by minor delimiter and then by major delimiter. For any non-null, non-empty elements, this will
     * append at least one major delimiter before it appends any items.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb             the StringBuilder (or similar) to append to; if null, this returns null
     * @param majorDelimiter the separator to put between arrays
     * @param minorDelimiter the separator to put between numbers
     * @param elements       a short 2D array; if null or empty, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoined2D(T sb, CharSequence majorDelimiter, CharSequence minorDelimiter, short[][] elements) {
        if(majorDelimiter == null || minorDelimiter == null ||
                majorDelimiter.equals(minorDelimiter) || majorDelimiter.length() <= 0 || minorDelimiter.length() <= 0)
            throw new IllegalArgumentException("The delimiters must be different, non-null, and non-empty.");
        if (sb == null || elements == null || elements.length == 0)
            return sb;
        try {
            for (int i = 0; i < elements.length; i++) {
                sb.append(majorDelimiter);
                appendJoined(sb, minorDelimiter, elements[i]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a byte 2D array, a major delimiter to separate the inner arrays, a minor delimiter to separate the items in
     * each inner array, and a StringBuilder to append to, appends to the StringBuilder all bytes from elements, in this
     * Base, separated by minor delimiter and then by major delimiter. For any non-null, non-empty elements, this will
     * append at least one major delimiter before it appends any items.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb             the StringBuilder (or similar) to append to; if null, this returns null
     * @param majorDelimiter the separator to put between arrays
     * @param minorDelimiter the separator to put between numbers
     * @param elements       a byte 2D array; if null or empty, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoined2D(T sb, CharSequence majorDelimiter, CharSequence minorDelimiter, byte[][] elements) {
        if(majorDelimiter == null || minorDelimiter == null ||
                majorDelimiter.equals(minorDelimiter) || majorDelimiter.length() <= 0 || minorDelimiter.length() <= 0)
            throw new IllegalArgumentException("The delimiters must be different, non-null, and non-empty.");
        if (sb == null || elements == null || elements.length == 0)
            return sb;
        try {
            for (int i = 0; i < elements.length; i++) {
                sb.append(majorDelimiter);
                appendJoined(sb, minorDelimiter, elements[i]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a char 2D array, a major delimiter to separate the inner arrays, a minor delimiter to separate the items in
     * each inner array, and a StringBuilder to append to, appends to the StringBuilder all chars from elements, in this
     * Base, separated by minor delimiter and then by major delimiter. For any non-null, non-empty elements, this will
     * append at least one major delimiter before it appends any items.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb             the StringBuilder (or similar) to append to; if null, this returns null
     * @param majorDelimiter the separator to put between arrays
     * @param minorDelimiter the separator to put between numbers
     * @param elements       a char 2D array; if null or empty, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoined2D(T sb, CharSequence majorDelimiter, CharSequence minorDelimiter, char[][] elements) {
        if(majorDelimiter == null || minorDelimiter == null ||
                majorDelimiter.equals(minorDelimiter) || majorDelimiter.length() <= 0 || minorDelimiter.length() <= 0)
            throw new IllegalArgumentException("The delimiters must be different, non-null, and non-empty.");
        if (sb == null || elements == null || elements.length == 0)
            return sb;
        try {
            for (int i = 0; i < elements.length; i++) {
                sb.append(majorDelimiter);
                appendJoined(sb, minorDelimiter, elements[i]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a double 2D array, a major delimiter to separate the inner arrays, a minor delimiter to separate the items in
     * each inner array, and a StringBuilder to append to, appends to the StringBuilder all doubles from elements, in this
     * Base using {@link #appendJoinedExact(CharSequence, CharSequence, double[])}, separated by minor delimiter and then by
     * major delimiter. For any non-null, non-empty elements, this will append at least one major delimiter before it
     * appends any items. Like appendJoinedExact(), this does not produce human-readable numbers.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb             the StringBuilder (or similar) to append to; if null, this returns null
     * @param majorDelimiter the separator to put between arrays
     * @param minorDelimiter the separator to put between numbers
     * @param elements       a double 2D array; if null or empty, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoinedExact2D(T sb, CharSequence majorDelimiter, CharSequence minorDelimiter, double[][] elements) {
        if(majorDelimiter == null || minorDelimiter == null ||
                majorDelimiter.equals(minorDelimiter) || majorDelimiter.length() <= 0 || minorDelimiter.length() <= 0)
            throw new IllegalArgumentException("The delimiters must be different, non-null, and non-empty.");
        if (sb == null || elements == null || elements.length == 0)
            return sb;
        try {
            for (int i = 0; i < elements.length; i++) {
                sb.append(majorDelimiter);
                appendJoinedExact(sb, minorDelimiter, elements[i]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a double 2D array, a major delimiter to separate the inner arrays, a minor delimiter to separate the items in
     * each inner array, and a StringBuilder to append to, appends to the StringBuilder all doubles from elements, in this
     * Base using {@link #appendJoinedDecimal(CharSequence, CharSequence, int, double[])}, separated by minor delimiter and then by
     * major delimiter. For any non-null, non-empty elements, this will append at least one major delimiter before it
     * appends any items.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb             the StringBuilder (or similar) to append to; if null, this returns null
     * @param majorDelimiter the separator to put between arrays
     * @param minorDelimiter the separator to put between numbers
     * @param lengthLimit an int that should be between 3 and 1000, used as the exact length for each appended number
     * @param elements       a double 2D array; if null or empty, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoinedDecimal2D(T sb, CharSequence majorDelimiter, CharSequence minorDelimiter,
                                               int lengthLimit, double[][] elements) {
        if(majorDelimiter == null || minorDelimiter == null ||
                majorDelimiter.equals(minorDelimiter) || majorDelimiter.length() <= 0 || minorDelimiter.length() <= 0)
            throw new IllegalArgumentException("The delimiters must be different, non-null, and non-empty.");
        if (sb == null || elements == null || elements.length == 0)
            return sb;
        try {
            for (int i = 0; i < elements.length; i++) {
                sb.append(majorDelimiter);
                appendJoinedDecimal(sb, minorDelimiter, lengthLimit, elements[i]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a double 2D array, a major delimiter to separate the inner arrays, a minor delimiter to separate the items in
     * each inner array, and a StringBuilder to append to, appends to the StringBuilder all doubles from elements, in this
     * Base using {@link #appendJoined(CharSequence, CharSequence, double[])}, separated by minor delimiter and then by
     * major delimiter. For any non-null, non-empty elements, this will append at least one major delimiter before it
     * appends any items. Like appendJoined(), this produces human-readable numbers using {@link #general(double)}.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb             the StringBuilder (or similar) to append to; if null, this returns null
     * @param majorDelimiter the separator to put between arrays
     * @param minorDelimiter the separator to put between numbers
     * @param elements       a double 2D array; if null or empty, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoined2D(T sb, CharSequence majorDelimiter, CharSequence minorDelimiter, double[][] elements) {
        if(majorDelimiter == null || minorDelimiter == null ||
                majorDelimiter.equals(minorDelimiter) || majorDelimiter.length() <= 0 || minorDelimiter.length() <= 0)
            throw new IllegalArgumentException("The delimiters must be different, non-null, and non-empty.");
        if (sb == null || elements == null || elements.length == 0)
            return sb;
        try {
            for (int i = 0; i < elements.length; i++) {
                sb.append(majorDelimiter);
                appendJoined(sb, minorDelimiter, elements[i]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a float 2D array, a major delimiter to separate the inner arrays, a minor delimiter to separate the items in
     * each inner array, and a StringBuilder to append to, appends to the StringBuilder all floats from elements, in this
     * Base using {@link #appendJoinedExact(CharSequence, CharSequence, float[])}, separated by minor delimiter and then by
     * major delimiter. For any non-null, non-empty elements, this will append at least one major delimiter before it
     * appends any items. Like appendJoinedExact(), this does not produce human-readable numbers.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb             the StringBuilder (or similar) to append to; if null, this returns null
     * @param majorDelimiter the separator to put between arrays
     * @param minorDelimiter the separator to put between numbers
     * @param elements       a float 2D array; if null or empty, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoinedExact2D(T sb, CharSequence majorDelimiter, CharSequence minorDelimiter, float[][] elements) {
        if(majorDelimiter == null || minorDelimiter == null ||
                majorDelimiter.equals(minorDelimiter) || majorDelimiter.length() <= 0 || minorDelimiter.length() <= 0)
            throw new IllegalArgumentException("The delimiters must be different, non-null, and non-empty.");
        if (sb == null || elements == null || elements.length == 0)
            return sb;
        try {
            for (int i = 0; i < elements.length; i++) {
                sb.append(majorDelimiter);
                appendJoinedExact(sb, minorDelimiter, elements[i]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a float 2D array, a major delimiter to separate the inner arrays, a minor delimiter to separate the items in
     * each inner array, and a StringBuilder to append to, appends to the StringBuilder all floats from elements, in this
     * Base using {@link #appendJoinedDecimal(CharSequence, CharSequence, int, float[])}, separated by minor delimiter and then by
     * major delimiter. For any non-null, non-empty elements, this will append at least one major delimiter before it
     * appends any items.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb             the StringBuilder (or similar) to append to; if null, this returns null
     * @param majorDelimiter the separator to put between arrays
     * @param minorDelimiter the separator to put between numbers
     * @param lengthLimit an int that should be between 3 and 1000, used as the exact length for each appended number
     * @param elements       a float 2D array; if null or empty, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoinedDecimal2D(T sb, CharSequence majorDelimiter, CharSequence minorDelimiter,
                                                                         int lengthLimit, float[][] elements) {
        if(majorDelimiter == null || minorDelimiter == null ||
                majorDelimiter.equals(minorDelimiter) || majorDelimiter.length() <= 0 || minorDelimiter.length() <= 0)
            throw new IllegalArgumentException("The delimiters must be different, non-null, and non-empty.");
        if (sb == null || elements == null || elements.length == 0)
            return sb;
        try {
            for (int i = 0; i < elements.length; i++) {
                sb.append(majorDelimiter);
                appendJoinedDecimal(sb, minorDelimiter, lengthLimit, elements[i]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a float 2D array, a major delimiter to separate the inner arrays, a minor delimiter to separate the items in
     * each inner array, and a StringBuilder to append to, appends to the StringBuilder all floats from elements, in this
     * Base using {@link #appendJoined(CharSequence, CharSequence, float[])}, separated by minor delimiter and then by
     * major delimiter. For any non-null, non-empty elements, this will append at least one major delimiter before it
     * appends any items. Like appendJoined(), this produces human-readable numbers using {@link #general(float)}.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb             the StringBuilder (or similar) to append to; if null, this returns null
     * @param majorDelimiter the separator to put between arrays
     * @param minorDelimiter the separator to put between numbers
     * @param elements       a float 2D array; if null or empty, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoined2D(T sb, CharSequence majorDelimiter, CharSequence minorDelimiter, float[][] elements) {
        if(majorDelimiter == null || minorDelimiter == null ||
                majorDelimiter.equals(minorDelimiter) || majorDelimiter.length() <= 0 || minorDelimiter.length() <= 0)
            throw new IllegalArgumentException("The delimiters must be different, non-null, and non-empty.");
        if (sb == null || elements == null || elements.length == 0)
            return sb;
        try {
            for (int i = 0; i < elements.length; i++) {
                sb.append(majorDelimiter);
                appendJoined(sb, minorDelimiter, elements[i]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    private static final long[][] long2D = new long[0][0];

    /**
     * Given a String containing sequences of numbers in this Base, with the sequences separated by instances of
     * majorDelimiter and the numbers within a sequence separated by minorDelimiter, returns those numbers as a 2D
     * long array. This is specifically meant to read the format produced by
     * {@link #appendJoined2D(CharSequence, CharSequence, CharSequence, long[][])}, including the initial majorDelimiter before each sequence.
     *
     * @param source         a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param majorDelimiter the separator between sequences
     * @param minorDelimiter the separator between numbers
     * @param startIndex     the first index, inclusive, in source to split from
     * @param endIndex       the last index, exclusive, in source to split from
     * @return a 2D long array of the numbers found in source
     */
    public long[][] longSplit2D(String source, String majorDelimiter, String minorDelimiter, int startIndex, int endIndex) {
        if(source == null || majorDelimiter == null || minorDelimiter == null ||
                majorDelimiter.equals(minorDelimiter) || majorDelimiter.length() <= 0 || minorDelimiter.length() <= 0)
            throw new IllegalArgumentException("The delimiters must be different, non-null, and non-empty.");
        if (endIndex <= startIndex || startIndex < 0 || startIndex >= source.length())
            return long2D;
        int amount = count(source, majorDelimiter, startIndex, endIndex);
        if (amount <= 0)
            return Arrays.copyOf(long2D, 0);
        long[][] splat = Arrays.copyOf(long2D, amount);
        int dl = majorDelimiter.length(), idx = startIndex, idx2;
        for (int i = 0; i < amount - 1; i++) {
            splat[i] = longSplit(source, minorDelimiter, idx + dl, idx = source.indexOf(majorDelimiter, idx + dl));
        }
        if ((idx2 = source.indexOf(majorDelimiter, idx + dl)) < 0 || idx2 >= endIndex) {
            splat[amount - 1] = longSplit(source, minorDelimiter, idx + dl, Math.min(source.length(), endIndex));
        } else {
            splat[amount - 1] = longSplit(source, minorDelimiter, idx + dl, idx2);
        }
        return splat;

    }

    /**
     * Given a String containing sequences of numbers in this Base, with the sequences separated by instances of
     * majorDelimiter and the numbers within a sequence separated by minorDelimiter, returns those numbers as a 2D
     * long array. This is specifically meant to read the format produced by
     * {@link #appendJoined2D(CharSequence, CharSequence, CharSequence, long[][])}, including the initial majorDelimiter before each sequence.
     *
     * @param source         a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param majorDelimiter the separator between sequences
     * @param minorDelimiter the separator between numbers
     * @return a 2D long array of the numbers found in source
     */
    public long[][] longSplit2D(String source, String majorDelimiter, String minorDelimiter) {
        return longSplit2D(source, majorDelimiter, minorDelimiter, 0, source == null ? 0 : source.length());
    }

    private static final int[][] int2D = new int[0][0];

    /**
     * Given a String containing sequences of numbers in this Base, with the sequences separated by instances of
     * majorDelimiter and the numbers within a sequence separated by minorDelimiter, returns those numbers as a 2D
     * int array. This is specifically meant to read the format produced by
     * {@link #appendJoined2D(CharSequence, CharSequence, CharSequence, int[][])}, including the initial majorDelimiter before each sequence.
     *
     * @param source         a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param majorDelimiter the separator between sequences
     * @param minorDelimiter the separator between numbers
     * @param startIndex     the first index, inclusive, in source to split from
     * @param endIndex       the last index, exclusive, in source to split from
     * @return a 2D int array of the numbers found in source
     */
    public int[][] intSplit2D(String source, String majorDelimiter, String minorDelimiter, int startIndex, int endIndex) {
        if(source == null || majorDelimiter == null || minorDelimiter == null ||
                majorDelimiter.equals(minorDelimiter) || majorDelimiter.length() <= 0 || minorDelimiter.length() <= 0)
            throw new IllegalArgumentException("The delimiters must be different, non-null, and non-empty.");
        if (endIndex <= startIndex || startIndex < 0 || startIndex >= source.length())
            return int2D;
        int amount = count(source, majorDelimiter, startIndex, endIndex);
        if (amount <= 0)
            return Arrays.copyOf(int2D, 0);
        int[][] splat = Arrays.copyOf(int2D, amount);
        int dl = majorDelimiter.length(), idx = startIndex, idx2;
        for (int i = 0; i < amount - 1; i++) {
            splat[i] = intSplit(source, minorDelimiter, idx + dl, idx = source.indexOf(majorDelimiter, idx + dl));
        }
        if ((idx2 = source.indexOf(majorDelimiter, idx + dl)) < 0 || idx2 >= endIndex) {
            splat[amount - 1] = intSplit(source, minorDelimiter, idx + dl, Math.min(source.length(), endIndex));
        } else {
            splat[amount - 1] = intSplit(source, minorDelimiter, idx + dl, idx2);
        }
        return splat;

    }

    /**
     * Given a String containing sequences of numbers in this Base, with the sequences separated by instances of
     * majorDelimiter and the numbers within a sequence separated by minorDelimiter, returns those numbers as a 2D
     * int array. This is specifically meant to read the format produced by
     * {@link #appendJoined2D(CharSequence, CharSequence, CharSequence, int[][])}, including the initial majorDelimiter before each sequence.
     *
     * @param source         a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param majorDelimiter the separator between sequences
     * @param minorDelimiter the separator between numbers
     * @return a 2D int array of the numbers found in source
     */
    public int[][] intSplit2D(String source, String majorDelimiter, String minorDelimiter) {
        return intSplit2D(source, majorDelimiter, minorDelimiter, 0, source == null ? 0 : source.length());
    }

    private static final short[][] short2D = new short[0][0];

    /**
     * Given a String containing sequences of numbers in this Base, with the sequences separated by instances of
     * majorDelimiter and the numbers within a sequence separated by minorDelimiter, returns those numbers as a 2D
     * short array. This is specifically meant to read the format produced by
     * {@link #appendJoined2D(CharSequence, CharSequence, CharSequence, short[][])}, including the initial majorDelimiter before each sequence.
     *
     * @param source         a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param majorDelimiter the separator between sequences
     * @param minorDelimiter the separator between numbers
     * @param startIndex     the first index, inclusive, in source to split from
     * @param endIndex       the last index, exclusive, in source to split from
     * @return a 2D short array of the numbers found in source
     */
    public short[][] shortSplit2D(String source, String majorDelimiter, String minorDelimiter, int startIndex, int endIndex) {
        if(source == null || majorDelimiter == null || minorDelimiter == null ||
                majorDelimiter.equals(minorDelimiter) || majorDelimiter.length() <= 0 || minorDelimiter.length() <= 0)
            throw new IllegalArgumentException("The delimiters must be different, non-null, and non-empty.");
        if (endIndex <= startIndex || startIndex < 0 || startIndex >= source.length())
            return short2D;
        int amount = count(source, majorDelimiter, startIndex, endIndex);
        if (amount <= 0)
            return Arrays.copyOf(short2D, 0);
        short[][] splat = Arrays.copyOf(short2D, amount);
        int dl = majorDelimiter.length(), idx = startIndex, idx2;
        for (int i = 0; i < amount - 1; i++) {
            splat[i] = shortSplit(source, minorDelimiter, idx + dl, idx = source.indexOf(majorDelimiter, idx + dl));
        }
        if ((idx2 = source.indexOf(majorDelimiter, idx + dl)) < 0 || idx2 >= endIndex) {
            splat[amount - 1] = shortSplit(source, minorDelimiter, idx + dl, Math.min(source.length(), endIndex));
        } else {
            splat[amount - 1] = shortSplit(source, minorDelimiter, idx + dl, idx2);
        }
        return splat;

    }

    /**
     * Given a String containing sequences of numbers in this Base, with the sequences separated by instances of
     * majorDelimiter and the numbers within a sequence separated by minorDelimiter, returns those numbers as a 2D
     * short array. This is specifically meant to read the format produced by
     * {@link #appendJoined2D(CharSequence, CharSequence, CharSequence, short[][])}, including the initial majorDelimiter before each sequence.
     *
     * @param source         a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param majorDelimiter the separator between sequences
     * @param minorDelimiter the separator between numbers
     * @return a 2D short array of the numbers found in source
     */
    public short[][] shortSplit2D(String source, String majorDelimiter, String minorDelimiter) {
        return shortSplit2D(source, majorDelimiter, minorDelimiter, 0, source == null ? 0 : source.length());
    }

    private static final byte[][] byte2D = new byte[0][0];

    /**
     * Given a String containing sequences of numbers in this Base, with the sequences separated by instances of
     * majorDelimiter and the numbers within a sequence separated by minorDelimiter, returns those numbers as a 2D
     * byte array. This is specifically meant to read the format produced by
     * {@link #appendJoined2D(CharSequence, CharSequence, CharSequence, byte[][])}, including the initial majorDelimiter before each sequence.
     *
     * @param source         a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param majorDelimiter the separator between sequences
     * @param minorDelimiter the separator between numbers
     * @param startIndex     the first index, inclusive, in source to split from
     * @param endIndex       the last index, exclusive, in source to split from
     * @return a 2D byte array of the numbers found in source
     */
    public byte[][] byteSplit2D(String source, String majorDelimiter, String minorDelimiter, int startIndex, int endIndex) {
        if(source == null || majorDelimiter == null || minorDelimiter == null ||
                majorDelimiter.equals(minorDelimiter) || majorDelimiter.length() <= 0 || minorDelimiter.length() <= 0)
            throw new IllegalArgumentException("The delimiters must be different, non-null, and non-empty.");
        if (endIndex <= startIndex || startIndex < 0 || startIndex >= source.length())
            return byte2D;
        int amount = count(source, majorDelimiter, startIndex, endIndex);
        if (amount <= 0)
            return Arrays.copyOf(byte2D, 0);
        byte[][] splat = Arrays.copyOf(byte2D, amount);
        int dl = majorDelimiter.length(), idx = startIndex, idx2;
        for (int i = 0; i < amount - 1; i++) {
            splat[i] = byteSplit(source, minorDelimiter, idx + dl, idx = source.indexOf(majorDelimiter, idx + dl));
        }
        if ((idx2 = source.indexOf(majorDelimiter, idx + dl)) < 0 || idx2 >= endIndex) {
            splat[amount - 1] = byteSplit(source, minorDelimiter, idx + dl, Math.min(source.length(), endIndex));
        } else {
            splat[amount - 1] = byteSplit(source, minorDelimiter, idx + dl, idx2);
        }
        return splat;

    }

    /**
     * Given a String containing sequences of numbers in this Base, with the sequences separated by instances of
     * majorDelimiter and the numbers within a sequence separated by minorDelimiter, returns those numbers as a 2D
     * byte array. This is specifically meant to read the format produced by
     * {@link #appendJoined2D(CharSequence, CharSequence, CharSequence, byte[][])}, including the initial majorDelimiter before each sequence.
     *
     * @param source         a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param majorDelimiter the separator between sequences
     * @param minorDelimiter the separator between numbers
     * @return a 2D byte array of the numbers found in source
     */
    public byte[][] byteSplit2D(String source, String majorDelimiter, String minorDelimiter) {
        return byteSplit2D(source, majorDelimiter, minorDelimiter, 0, source == null ? 0 : source.length());
    }

    private static final char[][] char2D = new char[0][0];

    /**
     * Given a String containing sequences of numbers in this Base, with the sequences separated by instances of
     * majorDelimiter and the numbers within a sequence separated by minorDelimiter, returns those numbers as a 2D
     * char array. This is specifically meant to read the format produced by
     * {@link #appendJoined2D(CharSequence, CharSequence, CharSequence, char[][])}, including the initial majorDelimiter before each sequence.
     *
     * @param source         a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param majorDelimiter the separator between sequences
     * @param minorDelimiter the separator between numbers
     * @param startIndex     the first index, inclusive, in source to split from
     * @param endIndex       the last index, exclusive, in source to split from
     * @return a 2D char array of the numbers found in source
     */
    public char[][] charSplit2D(String source, String majorDelimiter, String minorDelimiter, int startIndex, int endIndex) {
        if(source == null || majorDelimiter == null || minorDelimiter == null ||
                majorDelimiter.equals(minorDelimiter) || majorDelimiter.length() <= 0 || minorDelimiter.length() <= 0)
            throw new IllegalArgumentException("The delimiters must be different, non-null, and non-empty.");
        if (endIndex <= startIndex || startIndex < 0 || startIndex >= source.length())
            return char2D;
        int amount = count(source, majorDelimiter, startIndex, endIndex);
        if (amount <= 0)
            return Arrays.copyOf(char2D, 0);
        char[][] splat = Arrays.copyOf(char2D, amount);
        int dl = majorDelimiter.length(), idx = startIndex, idx2;
        for (int i = 0; i < amount - 1; i++) {
            splat[i] = charSplit(source, minorDelimiter, idx + dl, idx = source.indexOf(majorDelimiter, idx + dl));
        }
        if ((idx2 = source.indexOf(majorDelimiter, idx + dl)) < 0 || idx2 >= endIndex) {
            splat[amount - 1] = charSplit(source, minorDelimiter, idx + dl, Math.min(source.length(), endIndex));
        } else {
            splat[amount - 1] = charSplit(source, minorDelimiter, idx + dl, idx2);
        }
        return splat;

    }

    /**
     * Given a String containing sequences of numbers in this Base, with the sequences separated by instances of
     * majorDelimiter and the numbers within a sequence separated by minorDelimiter, returns those numbers as a 2D
     * char array. This is specifically meant to read the format produced by
     * {@link #appendJoined2D(CharSequence, CharSequence, CharSequence, char[][])}, including the initial majorDelimiter before
     * each sequence.
     *
     * @param source         a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param majorDelimiter the separator between sequences
     * @param minorDelimiter the separator between numbers
     * @return a 2D char array of the numbers found in source
     */
    public char[][] charSplit2D(String source, String majorDelimiter, String minorDelimiter) {
        return charSplit2D(source, majorDelimiter, minorDelimiter, 0, source == null ? 0 : source.length());
    }

    private static final double[][] double2D = new double[0][0];

    /**
     * Given a String containing sequences of numbers in this Base, with the sequences separated by instances of
     * majorDelimiter and the numbers within a sequence separated by minorDelimiter, returns those numbers as a 2D
     * double array. This is specifically meant to read the format produced by
     * {@link #appendJoinedExact2D(CharSequence, CharSequence, CharSequence, double[][])}, including the initial majorDelimiter
     * before each sequence.
     * This can read in doubles produced by this Base using {@link #signed(double)} or {@link #unsigned(double)}, but
     * not {@link #decimal(double)}, {@link #scientific(double)}, {@link #general(double)}, or {@link #friendly(double)}.
     *
     * @param source         a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param majorDelimiter the separator between sequences
     * @param minorDelimiter the separator between numbers
     * @param startIndex     the first index, inclusive, in source to split from
     * @param endIndex       the last index, exclusive, in source to split from
     * @return a 2D double array of the numbers found in source
     */
    public double[][] doubleSplitExact2D(String source, String majorDelimiter, String minorDelimiter, int startIndex, int endIndex) {
        if(source == null || majorDelimiter == null || minorDelimiter == null ||
                majorDelimiter.equals(minorDelimiter) || majorDelimiter.length() <= 0 || minorDelimiter.length() <= 0)
            throw new IllegalArgumentException("The delimiters must be different, non-null, and non-empty.");
        if (endIndex <= startIndex || startIndex < 0 || startIndex >= source.length())
            return double2D;
        int amount = count(source, majorDelimiter, startIndex, endIndex);
        if (amount <= 0)
            return Arrays.copyOf(double2D, 0);
        double[][] splat = Arrays.copyOf(double2D, amount);
        int dl = majorDelimiter.length(), idx = startIndex, idx2;
        for (int i = 0; i < amount - 1; i++) {
            splat[i] = doubleSplitExact(source, minorDelimiter, idx + dl, idx = source.indexOf(majorDelimiter, idx + dl));
        }
        if ((idx2 = source.indexOf(majorDelimiter, idx + dl)) < 0 || idx2 >= endIndex) {
            splat[amount - 1] = doubleSplitExact(source, minorDelimiter, idx + dl, Math.min(source.length(), endIndex));
        } else {
            splat[amount - 1] = doubleSplitExact(source, minorDelimiter, idx + dl, idx2);
        }
        return splat;

    }

    /**
     * Given a String containing sequences of numbers in this Base, with the sequences separated by instances of
     * majorDelimiter and the numbers within a sequence separated by minorDelimiter, returns those numbers as a 2D
     * double array. This is specifically meant to read the format produced by
     * {@link #appendJoinedExact2D(CharSequence, CharSequence, CharSequence, double[][])}, including the initial majorDelimiter
     * before each sequence.
     * This can read in doubles produced by this Base using {@link #signed(double)} or {@link #unsigned(double)}, but
     * not {@link #decimal(double)}, {@link #scientific(double)}, {@link #general(double)}, or {@link #friendly(double)}.
     *
     * @param source         a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param majorDelimiter the separator between sequences
     * @param minorDelimiter the separator between numbers
     * @return a 2D double array of the numbers found in source
     */
    public double[][] doubleSplitExact2D(String source, String majorDelimiter, String minorDelimiter) {
        return doubleSplitExact2D(source, majorDelimiter, minorDelimiter, 0, source == null ? 0 : source.length());
    }

    /**
     * Given a String containing sequences of numbers in this Base, with the sequences separated by instances of
     * majorDelimiter and the numbers within a sequence separated by minorDelimiter, returns those numbers as a 2D
     * double array. This is specifically meant to read the format produced by
     * {@link #appendJoined2D(CharSequence, CharSequence, CharSequence, double[][])} or
     * {@link #appendJoinedDecimal2D(CharSequence, CharSequence, CharSequence, int, double[][])},
     * including the initial majorDelimiter before each sequence.
     * This can read in doubles produced by any Base using {@link #decimal(double)}, {@link #scientific(double)},
     * {@link #general(double)}, or {@link #friendly(double)}, but not {@link #signed(double)} or {@link #unsigned(double)}.
     *
     * @param source         a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param majorDelimiter the separator between sequences
     * @param minorDelimiter the separator between numbers
     * @param startIndex     the first index, inclusive, in source to split from
     * @param endIndex       the last index, exclusive, in source to split from
     * @return a 2D double array of the numbers found in source
     */
    public double[][] doubleSplit2D(String source, String majorDelimiter, String minorDelimiter, int startIndex, int endIndex) {
        if(source == null || majorDelimiter == null || minorDelimiter == null ||
                majorDelimiter.equals(minorDelimiter) || majorDelimiter.length() <= 0 || minorDelimiter.length() <= 0)
            throw new IllegalArgumentException("The delimiters must be different, non-null, and non-empty.");
        if (endIndex <= startIndex || startIndex < 0 || startIndex >= source.length())
            return double2D;
        int amount = count(source, majorDelimiter, startIndex, endIndex);
        if (amount <= 0)
            return Arrays.copyOf(double2D, 0);
        double[][] splat = Arrays.copyOf(double2D, amount);
        int dl = majorDelimiter.length(), idx = startIndex, idx2;
        for (int i = 0; i < amount - 1; i++) {
            splat[i] = doubleSplit(source, minorDelimiter, idx + dl, idx = source.indexOf(majorDelimiter, idx + dl));
        }
        if ((idx2 = source.indexOf(majorDelimiter, idx + dl)) < 0 || idx2 >= endIndex) {
            splat[amount - 1] = doubleSplit(source, minorDelimiter, idx + dl, Math.min(source.length(), endIndex));
        } else {
            splat[amount - 1] = doubleSplit(source, minorDelimiter, idx + dl, idx2);
        }
        return splat;

    }

    /**
     * Given a String containing sequences of numbers in this Base, with the sequences separated by instances of
     * majorDelimiter and the numbers within a sequence separated by minorDelimiter, returns those numbers as a 2D
     * double array. This is specifically meant to read the format produced by
     * {@link #appendJoined2D(CharSequence, CharSequence, CharSequence, double[][])} or
     * {@link #appendJoinedDecimal2D(CharSequence, CharSequence, CharSequence, int, double[][])},
     * including the initial majorDelimiter before each sequence.
     * This can read in doubles produced by any Base using {@link #decimal(double)}, {@link #scientific(double)},
     * {@link #general(double)}, or {@link #friendly(double)}, but not {@link #signed(double)} or {@link #unsigned(double)}.
     *
     * @param source         a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param majorDelimiter the separator between sequences
     * @param minorDelimiter the separator between numbers
     * @return a 2D double array of the numbers found in source
     */
    public double[][] doubleSplit2D(String source, String majorDelimiter, String minorDelimiter) {
        return doubleSplit2D(source, majorDelimiter, minorDelimiter, 0, source == null ? 0 : source.length());
    }

    private static final float[][] float2D = new float[0][0];

    /**
     * Given a String containing sequences of numbers in this Base, with the sequences separated by instances of
     * majorDelimiter and the numbers within a sequence separated by minorDelimiter, returns those numbers as a 2D
     * float array. This is specifically meant to read the format produced by
     * {@link #appendJoinedExact2D(CharSequence, CharSequence, CharSequence, float[][])}, including the initial majorDelimiter
     * before each sequence.
     * This can read in floats produced by this Base using {@link #signed(float)} or {@link #unsigned(float)}, but
     * not {@link #decimal(float)}, {@link #scientific(float)}, {@link #general(float)}, or {@link #friendly(float)}.
     *
     * @param source         a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param majorDelimiter the separator between sequences
     * @param minorDelimiter the separator between numbers
     * @param startIndex     the first index, inclusive, in source to split from
     * @param endIndex       the last index, exclusive, in source to split from
     * @return a 2D float array of the numbers found in source
     */
    public float[][] floatSplitExact2D(String source, String majorDelimiter, String minorDelimiter, int startIndex, int endIndex) {
        if(source == null || majorDelimiter == null || minorDelimiter == null ||
                majorDelimiter.equals(minorDelimiter) || majorDelimiter.length() <= 0 || minorDelimiter.length() <= 0)
            throw new IllegalArgumentException("The delimiters must be different, non-null, and non-empty.");
        if (endIndex <= startIndex || startIndex < 0 || startIndex >= source.length())
            return float2D;
        int amount = count(source, majorDelimiter, startIndex, endIndex);
        if (amount <= 0)
            return Arrays.copyOf(float2D, 0);
        float[][] splat = Arrays.copyOf(float2D, amount);
        int dl = majorDelimiter.length(), idx = startIndex, idx2;
        for (int i = 0; i < amount - 1; i++) {
            splat[i] = floatSplitExact(source, minorDelimiter, idx + dl, idx = source.indexOf(majorDelimiter, idx + dl));
        }
        if ((idx2 = source.indexOf(majorDelimiter, idx + dl)) < 0 || idx2 >= endIndex) {
            splat[amount - 1] = floatSplitExact(source, minorDelimiter, idx + dl, Math.min(source.length(), endIndex));
        } else {
            splat[amount - 1] = floatSplitExact(source, minorDelimiter, idx + dl, idx2);
        }
        return splat;

    }

    /**
     * Given a String containing sequences of numbers in this Base, with the sequences separated by instances of
     * majorDelimiter and the numbers within a sequence separated by minorDelimiter, returns those numbers as a 2D
     * float array. This is specifically meant to read the format produced by
     * {@link #appendJoined2D(CharSequence, CharSequence, CharSequence, float[][])} or
     * {@link #appendJoinedDecimal2D(CharSequence, CharSequence, CharSequence, int, float[][])},
     * including the initial majorDelimiter before each sequence.
     * This can read in floats produced by this Base using {@link #signed(float)} or {@link #unsigned(float)}, but
     * not {@link #decimal(float)}, {@link #scientific(float)}, {@link #general(float)}, or {@link #friendly(float)}.
     *
     * @param source         a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param majorDelimiter the separator between sequences
     * @param minorDelimiter the separator between numbers
     * @return a 2D float array of the numbers found in source
     */
    public float[][] floatSplitExact2D(String source, String majorDelimiter, String minorDelimiter) {
        return floatSplitExact2D(source, majorDelimiter, minorDelimiter, 0, source == null ? 0 : source.length());
    }

    /**
     * Given a String containing sequences of numbers in this Base, with the sequences separated by instances of
     * majorDelimiter and the numbers within a sequence separated by minorDelimiter, returns those numbers as a 2D
     * float array. This is specifically meant to read the format produced by
     * {@link #appendJoined2D(CharSequence, CharSequence, CharSequence, float[][])} or
     * {@link #appendJoinedDecimal2D(CharSequence, CharSequence, CharSequence, int, float[][])},
     * including the initial majorDelimiter before each sequence.
     * This can read in floats produced by any Base using {@link #decimal(float)}, {@link #scientific(float)},
     * {@link #general(float)}, or {@link #friendly(float)}, but not {@link #signed(float)} or {@link #unsigned(float)}.
     *
     * @param source         a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param majorDelimiter the separator between sequences
     * @param minorDelimiter the separator between numbers
     * @param startIndex     the first index, inclusive, in source to split from
     * @param endIndex       the last index, exclusive, in source to split from
     * @return a 2D float array of the numbers found in source
     */
    public float[][] floatSplit2D(String source, String majorDelimiter, String minorDelimiter, int startIndex, int endIndex) {
        if(source == null || majorDelimiter == null || minorDelimiter == null ||
                majorDelimiter.equals(minorDelimiter) || majorDelimiter.length() <= 0 || minorDelimiter.length() <= 0)
            throw new IllegalArgumentException("The delimiters must be different, non-null, and non-empty.");
        if (endIndex <= startIndex || startIndex < 0 || startIndex >= source.length())
            return float2D;
        int amount = count(source, majorDelimiter, startIndex, endIndex);
        if (amount <= 0)
            return Arrays.copyOf(float2D, 0);
        float[][] splat = Arrays.copyOf(float2D, amount);
        int dl = majorDelimiter.length(), idx = startIndex, idx2;
        for (int i = 0; i < amount - 1; i++) {
            splat[i] = floatSplit(source, minorDelimiter, idx + dl, idx = source.indexOf(majorDelimiter, idx + dl));
        }
        if ((idx2 = source.indexOf(majorDelimiter, idx + dl)) < 0 || idx2 >= endIndex) {
            splat[amount - 1] = floatSplit(source, minorDelimiter, idx + dl, Math.min(source.length(), endIndex));
        } else {
            splat[amount - 1] = floatSplit(source, minorDelimiter, idx + dl, idx2);
        }
        return splat;

    }

    /**
     * Given a String containing sequences of numbers in this Base, with the sequences separated by instances of
     * majorDelimiter and the numbers within a sequence separated by minorDelimiter, returns those numbers as a 2D
     * float array. This is specifically meant to read the format produced by
     * {@link #appendJoined2D(CharSequence, CharSequence, CharSequence, float[][])}, including the initial majorDelimiter
     * before each sequence.
     * This can read in floats produced by any Base using {@link #decimal(float)}, {@link #scientific(float)},
     * {@link #general(float)}, or {@link #friendly(float)}, but not {@link #signed(float)} or {@link #unsigned(float)}.
     *
     * @param source         a String of numbers in this base, separated by a delimiter, with no trailing delimiter
     * @param majorDelimiter the separator between sequences
     * @param minorDelimiter the separator between numbers
     * @return a 2D float array of the numbers found in source
     */
    public float[][] floatSplit2D(String source, String majorDelimiter, String minorDelimiter) {
        return floatSplit2D(source, majorDelimiter, minorDelimiter, 0, source == null ? 0 : source.length());
    }

    /**
     * Given a long array and a delimiter to separate the items of that array, produces a String containing all longs
     * from elements, in this Base, separated by delimiter.
     *
     * @param delimiter the separator to put between numbers
     * @param elements  a long array; if null, this returns an empty String
     * @param start the first index in elements to use
     * @param length how many items to use from elements, at most
     * @return a String containing at most length numbers from elements, written in this Base, separated by delimiter
     */
    public String join(CharSequence delimiter, long[] elements, int start, int length) {
        if (elements == null || elements.length <= start || length <= 0)
            return "";
        StringBuilder sb = new StringBuilder(length << 3);
        appendSigned(sb, elements[start]);
        ++start;
        for (int c = 1; c < length && start < elements.length; start++, c++) {
            sb.append(delimiter);
            appendSigned(sb, elements[start]);
        }
        return sb.toString();
    }

    /**
     * Given a long array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all longs from elements, in this Base, separated by delimiter.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb        the StringBuilder (or similar) to append to; if null, this returns null
     * @param delimiter the separator to put between numbers
     * @param elements  a long array; if null, this returns sb without changes
     * @param start the first index in elements to use
     * @param length how many items to use from elements, at most
     * @return {@code sb}, with at most {@code length} items appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoined(T sb, CharSequence delimiter, long[] elements, int start, int length) {
        if (sb == null || elements == null || elements.length <= start || length <= 0)
            return sb;
        appendSigned(sb, elements[start]);
        ++start;
        try {
            for (int c = 1; c < length && start < elements.length; start++, c++) {
                sb.append(delimiter);
                appendSigned(sb, elements[start]);
            }
        } catch(IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a int array and a delimiter to separate the items of that array, produces a String containing all ints
     * from elements, in this Base, separated by delimiter.
     *
     * @param delimiter the separator to put between numbers
     * @param elements  a int array; if null, this returns an empty String
     * @param start the first index in elements to use
     * @param length how many items to use from elements, at most
     * @return a String containing at most length numbers from elements, written in this Base, separated by delimiter
     */
    public String join(CharSequence delimiter, int[] elements, int start, int length) {
        if (elements == null || elements.length <= start || length <= 0)
            return "";
        StringBuilder sb = new StringBuilder(length << 3);
        appendSigned(sb, elements[start]);
        ++start;
        for (int c = 1; c < length && start < elements.length; start++, c++) {
            sb.append(delimiter);
            appendSigned(sb, elements[start]);
        }
        return sb.toString();
    }

    /**
     * Given an int array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all ints from elements, in this Base, separated by delimiter.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb        the StringBuilder (or similar) to append to; if null, this returns null
     * @param delimiter the separator to put between numbers
     * @param elements  an int array; if null, this returns sb without changes
     * @param start the first index in elements to use
     * @param length how many items to use from elements, at most
     * @return {@code sb}, with at most {@code length} items appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoined(T sb, CharSequence delimiter, int[] elements, int start, int length) {
        if (sb == null || elements == null || elements.length <= start || length <= 0)
            return sb;
        appendSigned(sb, elements[start]);
        ++start;
        try {
            for (int c = 1; c < length && start < elements.length; start++, c++) {
                sb.append(delimiter);
                appendSigned(sb, elements[start]);
            }
        } catch(IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a short array and a delimiter to separate the items of that array, produces a String containing all shorts
     * from elements, in this Base, separated by delimiter.
     *
     * @param delimiter the separator to put between numbers
     * @param elements  a short array; if null, this returns an empty String
     * @param start the first index in elements to use
     * @param length how many items to use from elements, at most
     * @return a String containing at most length numbers from elements, written in this Base, separated by delimiter
     */
    public String join(CharSequence delimiter, short[] elements, int start, int length) {
        if (elements == null || elements.length <= start || length <= 0)
            return "";
        StringBuilder sb = new StringBuilder(length << 3);
        appendSigned(sb, elements[start]);
        ++start;
        for (int c = 1; c < length && start < elements.length; start++, c++) {
            sb.append(delimiter);
            appendSigned(sb, elements[start]);
        }
        return sb.toString();
    }

    /**
     * Given a short array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all shorts from elements, in this Base, separated by delimiter.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb        the StringBuilder (or similar) to append to; if null, this returns null
     * @param delimiter the separator to put between numbers
     * @param elements  a short array; if null, this returns sb without changes
     * @param start the first index in elements to use
     * @param length how many items to use from elements, at most
     * @return {@code sb}, with at most {@code length} items appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoined(T sb, CharSequence delimiter, short[] elements, int start, int length) {
        if (sb == null || elements == null || elements.length <= start || length <= 0)
            return sb;
        appendSigned(sb, elements[start]);
        ++start;
        try {
            for (int c = 1; c < length && start < elements.length; start++, c++) {
                sb.append(delimiter);
                appendSigned(sb, elements[start]);
            }
        } catch(IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a char array and a delimiter to separate the items of that array, produces a String containing all chars
     * from elements, in this Base, separated by delimiter.
     *
     * @param delimiter the separator to put between numbers
     * @param elements  a char array; if null, this returns an empty String
     * @param start the first index in elements to use
     * @param length how many items to use from elements, at most
     * @return a String containing at most length numbers from elements, written in this Base, separated by delimiter
     */
    public String join(CharSequence delimiter, char[] elements, int start, int length) {
        if (elements == null || elements.length <= start || length <= 0)
            return "";
        StringBuilder sb = new StringBuilder(length << 3);
        appendSigned(sb, elements[start]);
        ++start;
        for (int c = 1; c < length && start < elements.length; start++, c++) {
            sb.append(delimiter);
            appendSigned(sb, elements[start]);
        }
        return sb.toString();
    }

    /**
     * Given a char array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all chars from elements, in this Base, separated by delimiter.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb        the StringBuilder (or similar) to append to; if null, this returns null
     * @param delimiter the separator to put between numbers
     * @param elements  a char array; if null, this returns sb without changes
     * @param start the first index in elements to use
     * @param length how many items to use from elements, at most
     * @return {@code sb}, with at most {@code length} items appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoined(T sb, CharSequence delimiter, char[] elements, int start, int length) {
        if (sb == null || elements == null || elements.length <= start || length <= 0)
            return sb;
        appendSigned(sb, elements[start]);
        ++start;
        try {
            for (int c = 1; c < length && start < elements.length; start++, c++) {
                sb.append(delimiter);
                appendSigned(sb, elements[start]);
            }
        } catch(IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a byte array and a delimiter to separate the items of that array, produces a String containing all bytes
     * from elements, in this Base, separated by delimiter.
     *
     * @param delimiter the separator to put between numbers
     * @param elements  a byte array; if null, this returns an empty String
     * @param start the first index in elements to use
     * @param length how many items to use from elements, at most
     * @return a String containing at most length numbers from elements, written in this Base, separated by delimiter
     */
    public String join(CharSequence delimiter, byte[] elements, int start, int length) {
        if (elements == null || elements.length <= start || length <= 0)
            return "";
        StringBuilder sb = new StringBuilder(length << 3);
        appendSigned(sb, elements[start]);
        ++start;
        for (int c = 1; c < length && start < elements.length; start++, c++) {
            sb.append(delimiter);
            appendSigned(sb, elements[start]);
        }
        return sb.toString();
    }

    /**
     * Given a byte array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all bytes from elements, in this Base, separated by delimiter.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb        the StringBuilder (or similar) to append to; if null, this returns null
     * @param delimiter the separator to put between numbers
     * @param elements  a byte array; if null, this returns sb without changes
     * @param start the first index in elements to use
     * @param length how many items to use from elements, at most
     * @return {@code sb}, with at most {@code length} items appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoined(T sb, CharSequence delimiter, byte[] elements, int start, int length) {
        if (sb == null || elements == null || elements.length <= start || length <= 0)
            return sb;
        appendSigned(sb, elements[start]);
        ++start;
        try {
            for (int c = 1; c < length && start < elements.length; start++, c++) {
                sb.append(delimiter);
                appendSigned(sb, elements[start]);
            }
        } catch(IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a float array and a delimiter to separate the items of that array, produces a String containing all floats
     * from elements, in this Base, separated by delimiter.
     *
     * @param delimiter the separator to put between numbers
     * @param elements  a float array; if null, this returns an empty String
     * @param start the first index in elements to use
     * @param length how many items to use from elements, at most
     * @return a String containing at most length numbers from elements, written in this Base, separated by delimiter
     */
    public String join(CharSequence delimiter, float[] elements, int start, int length) {
        if (elements == null || elements.length <= start || length <= 0)
            return "";
        StringBuilder sb = new StringBuilder(length << 3);
        appendGeneral(sb, elements[start]);
        ++start;
        for (int c = 1; c < length && start < elements.length; start++, c++) {
            sb.append(delimiter);
            appendGeneral(sb, elements[start]);
        }
        return sb.toString();
    }

    /**
     * Given a float array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all floats from elements, in this Base, separated by delimiter.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb        the StringBuilder (or similar) to append to; if null, this returns null
     * @param delimiter the separator to put between numbers
     * @param elements  a float array; if null, this returns sb without changes
     * @param start the first index in elements to use
     * @param length how many items to use from elements, at most
     * @return {@code sb}, with at most {@code length} items appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoined(T sb, CharSequence delimiter, float[] elements, int start, int length) {
        if (sb == null || elements == null || elements.length <= start || length <= 0)
            return sb;
        appendGeneral(sb, elements[start]);
        ++start;
        try {
            for (int c = 1; c < length && start < elements.length; start++, c++) {
                sb.append(delimiter);
                appendGeneral(sb, elements[start]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a double array and a delimiter to separate the items of that array, produces a String containing all doubles
     * from elements, in this Base, separated by delimiter.
     *
     * @param delimiter the separator to put between numbers
     * @param elements  a double array; if null, this returns an empty String
     * @param start the first index in elements to use
     * @param length how many items to use from elements, at most
     * @return a String containing at most length numbers from elements, written in this Base, separated by delimiter
     */
    public String join(CharSequence delimiter, double[] elements, int start, int length) {
        if (elements == null || elements.length <= start || length <= 0)
            return "";
        StringBuilder sb = new StringBuilder(length << 3);
        appendGeneral(sb, elements[start]);
        ++start;
        for (int c = 1; c < length && start < elements.length; start++, c++) {
            sb.append(delimiter);
            appendGeneral(sb, elements[start]);
        }
        return sb.toString();
    }

    /**
     * Given a double array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all doubles from elements, in this Base, separated by delimiter.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb        the StringBuilder (or similar) to append to; if null, this returns null
     * @param delimiter the separator to put between numbers
     * @param elements  a double array; if null, this returns sb without changes
     * @param start the first index in elements to use
     * @param length how many items to use from elements, at most
     * @return {@code sb}, with at most {@code length} items appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoined(T sb, CharSequence delimiter, double[] elements, int start, int length) {
        if (sb == null || elements == null || elements.length <= start || length <= 0)
            return sb;
        appendGeneral(sb, elements[start]);
        ++start;
        try {
            for (int c = 1; c < length && start < elements.length; start++, c++) {
                sb.append(delimiter);
                appendGeneral(sb, elements[start]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a float array and a delimiter to separate the items of that array, produces a String containing all floats
     * from elements, in this Base, separated by delimiter.
     *
     * @param delimiter the separator to put between numbers
     * @param elements  a float array; if null, this returns an empty String
     * @param start the first index in elements to use
     * @param length how many items to use from elements, at most
     * @return a String containing at most length numbers from elements, written in this Base, separated by delimiter
     */
    public String joinExact(CharSequence delimiter, float[] elements, int start, int length) {
        if (elements == null || elements.length <= start || length <= 0)
            return "";
        StringBuilder sb = new StringBuilder(length << 3);
        appendSigned(sb, elements[start]);
        ++start;
        for (int c = 1; c < length && start < elements.length; start++, c++) {
            sb.append(delimiter);
            appendSigned(sb, elements[start]);
        }
        return sb.toString();
    }

    /**
     * Given a float array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all floats from elements, in this Base, separated by delimiter.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb        the StringBuilder (or similar) to append to; if null, this returns null
     * @param delimiter the separator to put between numbers
     * @param elements  a float array; if null, this returns sb without changes
     * @param start the first index in elements to use
     * @param length how many items to use from elements, at most
     * @return {@code sb}, with at most {@code length} items appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoinedExact(T sb, CharSequence delimiter, float[] elements, int start, int length) {
        if (elements == null || elements.length <= start || length <= 0)
            return sb;
        appendSigned(sb, elements[start]);
        ++start;
        try {
            for (int c = 1; c < length && start < elements.length; start++, c++) {
                sb.append(delimiter);
                appendSigned(sb, elements[start]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a double array and a delimiter to separate the items of that array, produces a String containing all doubles
     * from elements, in this Base, separated by delimiter.
     *
     * @param delimiter the separator to put between numbers
     * @param elements  a double array; if null, this returns an empty String
     * @param start the first index in elements to use
     * @param length how many items to use from elements, at most
     * @return a String containing at most length numbers from elements, written in this Base, separated by delimiter
     */
    public String joinExact(CharSequence delimiter, double[] elements, int start, int length) {
        if (elements == null || elements.length <= start || length <= 0)
            return "";
        StringBuilder sb = new StringBuilder(length << 3);
        appendSigned(sb, elements[start]);
        ++start;
        for (int c = 1; c < length && start < elements.length; start++, c++) {
            sb.append(delimiter);
            appendSigned(sb, elements[start]);
        }
        return sb.toString();
    }

    /**
     * Given a double array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all doubles from elements, in this Base, separated by delimiter.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb        the StringBuilder (or similar) to append to; if null, this returns null
     * @param delimiter the separator to put between numbers
     * @param elements  a double array; if null, this returns sb without changes
     * @param start the first index in elements to use
     * @param length how many items to use from elements, at most
     * @return {@code sb}, with at most {@code length} items appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public <T extends CharSequence & Appendable> T appendJoinedExact(T sb, CharSequence delimiter, double[] elements, int start, int length) {
        if (elements == null || elements.length <= start || length <= 0)
            return sb;
        appendSigned(sb, elements[start]);
        ++start;
        try {
            for (int c = 1; c < length && start < elements.length; start++, c++) {
                sb.append(delimiter);
                appendSigned(sb, elements[start]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Converts the given {@code number} to a String that Java can read in as a literal.
     * This can vary in how many chars it uses, since it does not show leading zeroes and may use a {@code -} sign.
     * This is identical to calling {@link #signed(int)} on {@link #BASE10}.
     *
     * @param number any int
     * @return a new String containing {@code number} in base-10
     */
    public static String readable(int number) {
        return BASE10.signed(number);
    }

    /**
     * Converts the given {@code number} to a String that Java can read in as a literal, appending the result to
     * {@code sb}. This can vary in how many chars it uses, since it does not show leading zeroes and may use a
     * {@code -} sign. This is identical to calling {@link #appendSigned(CharSequence, int)} on {@link #BASE10}.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb      a non-null StringBuilder (or similar) to append to
     * @param number  any int
     * @return {@code sb}, with the encoded {@code number} appended in base-10
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public static <T extends CharSequence & Appendable> T appendReadable(T sb, int number) {
        return BASE10.appendSigned(sb, number);
    }

    /**
     * Given an int array and a delimiter to separate the items of that array, produces a String containing all ints
     * from elements, in a way Java can read each item as a literal, separated by delimiter.
     * This is identical to calling {@link #join(CharSequence, int[])} on {@link #BASE10}.
     *
     * @param delimiter the separator to put between numbers
     * @param elements  an int array; if null, this returns an empty String
     * @return a String containing all numbers in elements, written as literals, separated by delimiter
     */
    public static String joinReadable(CharSequence delimiter, int[] elements) {
        return BASE10.join(delimiter, elements);
    }

    /**
     * Given an int array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all ints from elements, in a way Java can read each item as a literal, separated by delimiter.
     * This is identical to calling {@link #appendJoined(CharSequence, CharSequence, int[])} on {@link #BASE10}.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb        a non-null StringBuilder (or similar) to append to
     * @param delimiter the separator to put between numbers
     * @param elements  an int array; if null, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public static <T extends CharSequence & Appendable> T appendJoinedReadable(T sb, CharSequence delimiter, int[] elements) {
        return BASE10.appendJoined(sb, delimiter, elements);
    }

    /**
     * Given a String containing int items in Java syntax, separated by instances of delimiter, returns those numbers
     * as an int array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     * This is identical to calling {@link #intSplit(String, String, int, int)} on {@link #BASE10}.
     *
     * @param source     a String of number literals (as in Java source code), separated by a delimiter, with no trailing delimiter
     * @param delimiter  the String that separates numbers in the source
     * @param startIndex the first index, inclusive, in source to split from
     * @param endIndex   the last index, exclusive, in source to split from
     * @return an int array of the numbers found in source
     */
    public static int[] intSplitReadable(String source, String delimiter, int startIndex, int endIndex) {
        return BASE10.intSplit(source, delimiter, startIndex, endIndex);
    }

    /**
     * Given a String containing int items in Java syntax, separated by instances of delimiter, returns those numbers
     * as an int array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     * This is identical to calling {@link #intSplit(String, String)} on {@link #BASE10}.
     *
     * @param source    a String of number literals (as in Java source code), separated by a delimiter, with no trailing delimiter
     * @param delimiter the String that separates numbers in the source
     * @return an int array of the numbers found in source
     */
    public static int[] intSplitReadable(String source, String delimiter) {
        return BASE10.intSplit(source, delimiter);
    }

    /**
     * Converts the given {@code number} to a String that Java can read in as a literal.
     * This can vary in how many chars it uses, since it does not show leading zeroes and may use a {@code -} sign.
     *
     * @param number any long
     * @return a new String containing {@code number} in base-10 with 'L' appended
     */
    public static String readable(long number) {
        final int length8Byte = Base.BASE10.length8Byte;
        final int base = 10;
        final StringBuilder progress = Base.BASE2.progress;
        final char[] toEncoded = Base.BASE10.toEncoded;
        final char negativeSign = '-';
        int run = length8Byte;
        final long sign = number >> -1;
        // number is made negative because 0x8000000000000000L and -(0x8000000000000000L) are both negative.
        // then modulus later will also return a negative number or 0, and we can negate that to get a good index.
        number = -(number + sign ^ sign);
        for (; ; run--) {
            progress.setCharAt(run, toEncoded[(int) -(number % base)]);
            if ((number /= 10) == 0)
                break;
        }
        if (sign != 0) {
            progress.setCharAt(--run, negativeSign);
        }
        progress.setCharAt(length8Byte+1, 'L');
        return progress.substring(run, length8Byte + 2);
    }

    /**
     * Converts the given {@code number} to a String that Java can read in as a literal, appending the result to
     * {@code sb}. This can vary in how many chars it uses, since it does not show leading zeroes and may use a
     * {@code -} sign.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb a non-null StringBuilder (or similar) that will be modified (appended to)
     * @param number  any long
     * @return {@code sb}, with the encoded {@code number} and 'L' appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public static <T extends CharSequence & Appendable> T appendReadable(T sb, long number) {
        final int length8Byte = Base.BASE10.length8Byte;
        final int base = 10;
        final StringBuilder progress = Base.BASE2.progress;
        final char[] toEncoded = Base.BASE10.toEncoded;
        final char negativeSign = '-';
        int run = length8Byte;
        final long sign = number >> -1;
        // number is made negative because 0x8000000000000000L and -(0x8000000000000000L) are both negative.
        // then modulus later will also return a negative number or 0, and we can negate that to get a good index.
        number = -(number + sign ^ sign);
        for (; ; run--) {
            progress.setCharAt(run, toEncoded[(int) -(number % base)]);
            if ((number /= base) == 0)
                break;
        }
        if (sign != 0) {
            progress.setCharAt(--run, negativeSign);
        }
        progress.setCharAt(length8Byte+1, 'L');
        try {
            sb.append(progress, run, length8Byte + 2);
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a long array and a delimiter to separate the items of that array, produces a String containing all longs
     * from elements, in a way Java can read each item as a literal, separated by delimiter.
     *
     * @param delimiter the separator to put between numbers
     * @param elements  a long array; if null, this returns an empty String
     * @return a String containing all numbers in elements, written as literals, separated by delimiter
     */
    public static String joinReadable(CharSequence delimiter, long[] elements) {
        if (elements == null || elements.length == 0)
            return "";
        StringBuilder sb = new StringBuilder(elements.length << 3);
        appendReadable(sb, elements[0]);
        for (int i = 1; i < elements.length; i++) {
            sb.append(delimiter);
            appendReadable(sb, elements[i]);
        }
        return sb.toString();
    }

    /**
     * Given a long array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all longs from elements, in a way Java can read each item as a literal, separated by delimiter.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb        the StringBuilder (or similar) to append to; if null, this returns null
     * @param delimiter the separator to put between numbers
     * @param elements  a long array; if null, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public static <T extends CharSequence & Appendable> T appendJoinedReadable(T sb, CharSequence delimiter, long[] elements) {
        if (elements == null || elements.length == 0)
            return sb;
        appendReadable(sb, elements[0]);
        try {
            for (int i = 1; i < elements.length; i++) {
                sb.append(delimiter);
                appendReadable(sb, elements[i]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a String containing long items in Java syntax, separated by instances of delimiter, returns those numbers
     * as a long array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     *
     * @param source     a String of number literals (as in Java source code), separated by a delimiter, with no trailing delimiter
     * @param delimiter  the String that separates numbers in the source
     * @param startIndex the first index, inclusive, in source to split from
     * @param endIndex   the last index, exclusive, in source to split from
     * @return a long array of the numbers found in source
     */
    public static long[] longSplitReadable(String source, String delimiter, int startIndex, int endIndex) {
        if (source == null || delimiter == null || delimiter.isEmpty() || endIndex <= startIndex || startIndex < 0 || startIndex >= source.length())
            return new long[0];
        int amount = count(source, delimiter, startIndex, endIndex);
        if (amount <= 0)
            return new long[]{Base.BASE10.readLong(source, startIndex, endIndex)};
        long[] splat = new long[amount + 1];
        int dl = delimiter.length()+1, idx = startIndex - dl, idx2;
        for (int i = 0; i < amount; i++) {
            splat[i] = Base.BASE10.readLong(source, idx + dl, idx = source.indexOf('L', idx + dl));
        }
        if ((idx2 = source.indexOf('L', idx + dl)) < 0 || idx2 >= endIndex) {
            splat[amount] = Base.BASE10.readLong(source, idx + dl, Math.min(source.length(), endIndex));
        } else {
            splat[amount] = Base.BASE10.readLong(source, idx + dl, idx2);
        }
        return splat;
    }

    /**
     * Given a String containing long items in Java syntax, separated by instances of delimiter, returns those numbers
     * as a long array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     *
     * @param source    a String of number literals (as in Java source code), separated by a delimiter, with no trailing delimiter
     * @param delimiter the String that separates numbers in the source
     * @return a long array of the numbers found in source
     */
    public static long[] longSplitReadable(String source, String delimiter) {
        return longSplitReadable(source, delimiter, 0, source == null ? 0 : source.length());
    }

    /**
     * Converts the given {@code number} to a String that Java can read in as a literal.
     * This can vary in how many chars it uses.
     * This is identical to calling {@link #general(double)} on {@link #BASE10}.
     *
     * @param number any double
     * @return a new String containing {@code number} in base-10
     */
    public static String readable(double number) {
        return BASE10.general(number);
    }

    /**
     * Converts the given {@code number} to a String that Java can read in as a literal, appending the result to
     * {@code sb}. This can vary in how many chars it uses.
     * This is identical to calling {@link #appendGeneral(CharSequence, double)} on {@link #BASE10}.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb a non-null StringBuilder (or similar) that will be modified (appended to)
     * @param number  any double
     * @return {@code sb}, with the encoded {@code number} appended in base-10
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public static <T extends CharSequence & Appendable> T appendReadable(T sb, double number) {
        return BASE10.appendGeneral(sb, number);
    }

    /**
     * Given a double array and a delimiter to separate the items of that array, produces a String containing all doubles
     * from elements, in a way Java can read each item as a literal, separated by delimiter.
     * This is identical to calling {@link #join(CharSequence, double[])} on {@link #BASE10}.
     *
     * @param delimiter the separator to put between numbers
     * @param elements  a double array; if null, this returns an empty String
     * @return a String containing all numbers in elements, written as literals, separated by delimiter
     */
    public static String joinReadable(CharSequence delimiter, double[] elements) {
        return BASE10.join(delimiter, elements);
    }

    /**
     * Given a double array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all doubles from elements, in a way Java can read each item as a literal, separated by delimiter.
     * This is identical to calling {@link #appendJoined(CharSequence, CharSequence, double[])} on {@link #BASE10}.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb        the StringBuilder (or similar) to append to; if null, this returns null
     * @param delimiter the separator to put between numbers
     * @param elements  a double array; if null, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public static <T extends CharSequence & Appendable> T appendJoinedReadable(T sb, CharSequence delimiter, double[] elements) {
        return BASE10.appendJoined(sb, delimiter, elements);
    }

    /**
     * Given a String containing double items in Java syntax, separated by instances of delimiter, returns those numbers
     * as a double array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     * This is identical to calling {@link #doubleSplit(String, String, int, int)} on {@link #BASE10}.
     *
     * @param source     a String of number literals (as in Java source code), separated by a delimiter, with no trailing delimiter
     * @param delimiter  the String that separates numbers in the source
     * @param startIndex the first index, inclusive, in source to split from
     * @param endIndex   the last index, exclusive, in source to split from
     * @return a double array of the numbers found in source
     */
    public static double[] doubleSplitReadable(String source, String delimiter, int startIndex, int endIndex) {
        return BASE10.doubleSplit(source, delimiter, startIndex, endIndex);
    }

    /**
     * Given a String containing double items in Java syntax, separated by instances of delimiter, returns those numbers
     * as a double array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     * This is identical to calling {@link #doubleSplit(String, String)} on {@link #BASE10}.
     *
     * @param source    a String of number literals (as in Java source code), separated by a delimiter, with no trailing delimiter
     * @param delimiter the String that separates numbers in the source
     * @return a double array of the numbers found in source
     */
    public static double[] doubleSplitReadable(String source, String delimiter) {
        return BASE10.doubleSplit(source, delimiter);
    }


    /**
     * Converts the given {@code number} to a String that Java can read in as a literal.
     * This can vary in how many chars it uses.
     *
     * @param number any float
     * @return a new String containing {@code number} in base-10
     */
    public static String readable(float number) {
        return RyuFloat.general(number) + "f";
    }

    /**
     * Converts the given {@code number} to a String that Java can read in as a literal, appending the result to
     * {@code sb}. This can vary in how many chars it uses.
     * This is identical to calling {@link #appendGeneral(CharSequence, float)} on {@link #BASE10} and then calling
     * {@link StringBuilder#append(char)} on that to append {@code 'f'}.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb a non-null StringBuilder (or similar) that will be modified (appended to)
     * @param number  any float
     * @return {@code sb}, with the encoded {@code number} appended in base-10
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public static <T extends CharSequence & Appendable> T appendReadable(T sb, float number) {
        try {
            BASE10.appendGeneral(sb, number).append('f');
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a float array and a delimiter to separate the items of that array, produces a String containing all floats
     * from elements, in a way Java can read each item as a literal, separated by delimiter.
     *
     * @param delimiter the separator to put between numbers
     * @param elements  a float array; if null, this returns an empty String
     * @return a String containing all numbers in elements, written in base-10, separated by delimiter
     */
    public static String joinReadable(CharSequence delimiter, float[] elements) {
        if (elements == null || elements.length == 0)
            return "";
        StringBuilder sb = new StringBuilder(elements.length << 3);
        appendReadable(sb, elements[0]);
        for (int i = 1; i < elements.length; i++) {
            sb.append(delimiter);
            appendReadable(sb, elements[i]);
        }
        return sb.toString();
    }

    /**
     * Given a float array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all floats from elements, in a way Java can read each item as a literal, separated by delimiter.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb        the StringBuilder (or similar) to append to; if null, this returns null
     * @param delimiter the separator to put between numbers
     * @param elements  a float array; if null, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public static <T extends CharSequence & Appendable> T appendJoinedReadable(T sb, CharSequence delimiter, float[] elements) {
        if (sb == null || elements == null || elements.length == 0)
            return sb;
        appendReadable(sb, elements[0]);
        try {
            for (int i = 1; i < elements.length; i++) {
                sb.append(delimiter);
                appendReadable(sb, elements[i]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a String containing float items in Java syntax, separated by instances of delimiter, returns those numbers
     * as a float array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     * This is identical to calling {@link #floatSplit(String, String, int, int)} on {@link #BASE10}.
     *
     * @param source     a String of number literals (as in Java source code), separated by a delimiter, with no trailing delimiter
     * @param delimiter  the String that separates numbers in the source
     * @param startIndex the first index, inclusive, in source to split from
     * @param endIndex   the last index, exclusive, in source to split from
     * @return a float array of the numbers found in source
     */
    public static float[] floatSplitReadable(String source, String delimiter, int startIndex, int endIndex) {
        if (source == null || delimiter == null || delimiter.isEmpty() || endIndex <= startIndex || startIndex < 0 || startIndex >= source.length())
            return new float[0];
        int amount = count(source, delimiter, startIndex, endIndex);
        if (amount <= 0)
            return new float[]{Base.BASE10.readFloat(source, startIndex, endIndex)};
        float[] splat = new float[amount + 1];
        int dl = delimiter.length()+1, idx = startIndex - dl, idx2;
        for (int i = 0; i < amount; i++) {
            splat[i] = Base.BASE10.readFloat(source, idx + dl, idx = source.indexOf('f', idx + dl));
        }
        if ((idx2 = source.indexOf('f', idx + dl)) < 0 || idx2 >= endIndex) {
            splat[amount] = Base.BASE10.readFloat(source, idx + dl, Math.min(source.length(), endIndex));
        } else {
            splat[amount] = Base.BASE10.readFloat(source, idx + dl, idx2);
        }
        return splat;
    }

    /**
     * Given a String containing float items in Java syntax, separated by instances of delimiter, returns those numbers
     * as a float array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     * This is identical to calling {@link #floatSplit(String, String)} on {@link #BASE10}.
     *
     * @param source    a String of number literals (as in Java source code), separated by a delimiter, with no trailing delimiter
     * @param delimiter the String that separates numbers in the source
     * @return a float array of the numbers found in source
     */
    public static float[] floatSplitReadable(String source, String delimiter) {
        return floatSplitReadable(source, delimiter, 0, source == null ? 0 : source.length());
    }

    /**
     * Converts the given {@code value} to a String that Java can read in as a literal.
     * This writes a char literal as a Unicode escape every time, in single quotes.
     * Because the quartets {@code 000A}, {@code 000D}, {@code 0027}, and {@code 005C} aren't valid after a backslash-u
     * pair, this must write them using their escaped forms {@code \ n }, {@code \ r }, {@code \ ' }, and {@code \ \ }
     * (without any spaces).
     *
     * @param value any char
     * @return a new String containing {@code value} as a char literal in single quotes
     */
    public static String readable(char value) {
        switch (value) {
            case '\r': return "'\\r'";
            case '\n': return "'\\n'";
            case '\'': return "'\\''";
            case '\\': return "'\\\\'";
        }
        final StringBuilder progress = Base.BASE2.progress;
        final char[] toEncoded = Base.BASE10.toEncoded;
        final int len = 3;
        for (int i = 0; i <= len; i++) {
            int quotient = value >>> 4;
            progress.setCharAt(len - i + 3, toEncoded[(value & 0xFFFF) - (quotient << 4)]);
            value = (char) quotient;
        }
        progress.setCharAt(1, '\\');
        progress.setCharAt(2, 'u');
        progress.setCharAt(0, '\'');
        progress.setCharAt(7, '\'');
        return progress.substring(0, 8);
    }

    /**
     * Converts the given {@code value} to a String that Java can read in as a literal, appending the result to
     * {@code builder}. This writes a char literal as a Unicode escape every time, in single quotes.
     * Because the quartets {@code 000A}, {@code 000D}, {@code 0027}, and {@code 005C} aren't valid after a backslash-u
     * pair, this must write them using their escaped forms {@code \ n }, {@code \ r }, {@code \ ' }, and {@code \ \ }
     * (without any spaces).
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param builder a non-null StringBuilder (or similar) that will be modified (appended to)
     * @param value  any char
     * @return {@code builder}, with the encoded {@code value} appended as a char literal in single quotes
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public static <T extends CharSequence & Appendable> T appendReadable(T builder, char value) {
        try {
            switch (value) {
                case '\r':
                    builder.append("'\\r'"); return builder;
                case '\n':
                    builder.append("'\\n'"); return builder;
                case '\'':
                    builder.append("'\\''"); return builder;
                case '\\':
                    builder.append("'\\\\'"); return builder;
            }
            final StringBuilder progress = Base.BASE2.progress;
            final char[] toEncoded = Base.BASE10.toEncoded;
            final int len = 3;
            for (int i = 0; i <= len; i++) {
                int quotient = value >>> 4;
                progress.setCharAt(len - i + 3, toEncoded[(value & 0xFFFF) - (quotient << 4)]);
                value = (char) quotient;
            }
            progress.setCharAt(1, '\\');
            progress.setCharAt(2, 'u');
            progress.setCharAt(0, '\'');
            progress.setCharAt(7, '\'');
            builder.append(progress, 0, 8);
        } catch (IOException ignored) {
        }
        return builder;
    }

    /**
     * Given a char array and a delimiter to separate the items of that array, produces a String containing all chars
     * from elements, in a way Java can read each item as a literal, separated by delimiter.
     * Because the quartets {@code 000A}, {@code 000D}, {@code 0027}, and {@code 005C} aren't valid after a backslash-u
     * pair, this must write them using their escaped forms {@code \ n }, {@code \ r }, {@code \ ' }, and {@code \ \ }
     * (without any spaces).
     *
     * @param delimiter the separator to put between values
     * @param elements  a char array; if null, this returns an empty String
     * @return a String containing all values in elements, written as literals, separated by delimiter
     */
    public static String joinReadable(CharSequence delimiter, char[] elements) {
        if (elements == null || elements.length == 0)
            return "";
        StringBuilder sb = new StringBuilder(elements.length * 10);
        appendReadable(sb, elements[0]);
        for (int i = 1; i < elements.length; i++) {
            sb.append(delimiter);
            appendReadable(sb, elements[i]);
        }
        return sb.toString();
    }

    /**
     * Given a char array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all chars from elements, in a way Java can read each item as a literal, separated by delimiter.
     * Because the quartets {@code 000A}, {@code 000D}, {@code 0027}, and {@code 005C} aren't valid after a backslash-u
     * pair, this must write them using their escaped forms {@code \ n }, {@code \ r }, {@code \ ' }, and {@code \ \ }
     * (without any spaces).
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb        the StringBuilder (or similar) to append to; if null, this returns null
     * @param delimiter the separator to put between values
     * @param elements  a char array; if null, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public static <T extends CharSequence & Appendable> T appendJoinedReadable(T sb, CharSequence delimiter, char[] elements) {
        if (elements == null || elements.length == 0)
            return sb;
        appendReadable(sb, elements[0]);
        try {

            for (int i = 1; i < elements.length; i++) {
                sb.append(delimiter);
                appendReadable(sb, elements[i]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Acts much like {@link #readChar(CharSequence, int, int)}, but reads around the initial single quote and backslash
     * and special-cases four char values that cannot be given hex-quartet Unicode
     * escapes: carriage return, line feed, apostrophe, and backslash. If it doesn't find one of those escapes, it falls
     * back to {@link #readChar(CharSequence, int, int)} on {@link #BASE16}, still skipping the initial quote-backslash.
     * @param source a CharSequence, such as a String, containing a single quote, then one of ({@code u} followed by 4 hex digits), (r), (n), ('), or (\)
     * @return the char that source represents
     */
    public static char readCharReadable(final CharSequence source) {
        return readCharReadable(source, 0, source == null ? 0 : source.length());
    }

    /**
     * Acts much like {@link #readChar(CharSequence, int, int)}, but reads around the initial single quote and backslash
     * and special-cases four char values that cannot be given hex-quartet Unicode
     * escapes: carriage return, line feed, apostrophe, and backslash. If it doesn't find one of those escapes, it falls
     * back to {@link #readChar(CharSequence, int, int)} on {@link #BASE16}, still skipping the initial quote-backslash.
     * @param source a CharSequence, such as a String, containing a single quote, then one of ({@code u} followed by 4 hex digits), (r), (n), ('), or (\)
     * @param start  the (inclusive) first character position in source to read
     * @param end    the (exclusive) last character position in source to read (this after reading 'u' and then enough chars to represent the largest possible value, or an escaped char)
     * @return the char that source represents
     */
    public static char readCharReadable(CharSequence source, int start, int end) {
        int len;
        if (source == null || start < 0 || end <= 2 || end - start <= 2 || (len = source.length()) - start <= 2 || end > len)
            return '\u0000';
        switch (source.charAt(start + 2)) {
            case 'r': return '\r';
            case 'n': return '\n';
            case '\'': return '\'';
            case '\\': return '\\';
        }
        return Base.BASE16.readChar(source, start+3, end);
    }

    /**
     * Acts much like {@link #readChar(char[], int, int)}, but reads around the initial single quote and backslash
     * and special-cases four char values that cannot be given hex-quartet Unicode
     * escapes: carriage return, line feed, apostrophe, and backslash. If it doesn't find one of those escapes, it falls
     * back to {@link #readChar(char[], int, int)} on {@link #BASE16}, still skipping the initial quote-backslash.
     * @param source a char array containing a single quote, then one of ({@code u} followed by 4 hex digits), (r), (n), ('), or (\)
     * @param start  the (inclusive) first character position in source to read
     * @param end    the (exclusive) last character position in source to read (this after reading 'u' and then enough chars to represent the largest possible value, or an escaped char)
     * @return the char that source represents
     */
    public static char readCharReadable(char[] source, int start, int end) {
        int len;
        if (source == null || start < 0 || end <= 2 || end - start <= 2 || (len = source.length) - start <= 2 || end > len)
            return '\u0000';
        switch (source[start + 2]) {
            case 'r': return '\r';
            case 'n': return '\n';
            case '\'': return '\'';
            case '\\': return '\\';
        }
        return Base.BASE16.readChar(source, start+3, end);
    }

    /**
     * Given a String containing char items in Java syntax, separated by instances of delimiter, returns those values
     * as a char array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     * Note that this reads in chars as a specific subset of Java source code: single-quoted hex quartets escaped with a
     * backslash and {@code u}, separated by {@code delimiter} (which is almost always {@code ","} or {@code ", "}).
     * Because the quartets {@code 000A}, {@code 000D}, {@code 0027}, and {@code 005C} aren't valid after a backslash-u
     * pair, this must read them using their escaped forms {@code \ n }, {@code \ r }, {@code \ ' }, and {@code \ \ }
     * (without any spaces).
     *
     * @param source     a String of char literals (as in source code), separated by a delimiter, with no trailing delimiter
     * @param delimiter  the String that separates values in the source
     * @param startIndex the first index, inclusive, in source to split from
     * @param endIndex   the last index, exclusive, in source to split from
     * @return a char array of the chars found in source
     */
    public static char[] charSplitReadable(String source, String delimiter, int startIndex, int endIndex) {
        if (source == null || delimiter == null || delimiter.isEmpty() || endIndex <= startIndex || startIndex < 0 || startIndex >= source.length())
            return new char[0];
        int amount = count(source, delimiter, startIndex, endIndex);
        if (amount <= 0)
            return new char[]{readCharReadable(source, startIndex, endIndex)};
        char[] splat = new char[amount + 1];
        int dl = delimiter.length(), idx = startIndex - dl, idx2;
        for (int i = 0; i < amount; i++) {
            splat[i] = readCharReadable(source, idx + dl, idx = source.indexOf(delimiter, idx + dl));
        }
        if ((idx2 = source.indexOf(delimiter, idx + dl)) < 0 || idx2 >= endIndex) {
            splat[amount] = readCharReadable(source, idx + dl, Math.min(source.length(), endIndex));
        } else {
            splat[amount] = readCharReadable(source, idx + dl, idx2);
        }
        return splat;
    }

    /**
     * Given a String containing char items in Java syntax, separated by instances of delimiter, returns those values
     * as a char array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     * Note that this reads in chars as a specific subset of Java source code: single-quoted hex quartets escaped with a
     * backslash and {@code u}, separated by {@code delimiter} (which is almost always {@code ","} or {@code ", "}).
     * Because the quartets {@code 000A}, {@code 000D}, {@code 0027}, and {@code 005C} aren't valid after a backslash-u
     * pair, this must read them using their escaped forms {@code \ n }, {@code \ r }, {@code \ ' }, and {@code \ \ }
     * (without any spaces).
     *
     * @param source    a String of char literals (as in source code), separated by a delimiter, with no trailing delimiter
     * @param delimiter the String that separates values in the source
     * @return a char array of the chars found in source
     */
    public static char[] charSplitReadable(String source, String delimiter) {
        return charSplitReadable(source, delimiter, 0, source == null ? 0 : source.length());
    }


    /**
     * Converts the given {@code value} to a String that Java can read in as a literal.
     * This uses 4 chars for "true" or 5 chars for "false".
     *
     * @param value any boolean
     * @return a new String containing {@code value} as "true" or "false"
     */
    public static String readable(boolean value) {
        return value ? "true" : "false";
    }

    /**
     * Converts the given {@code value} to a String that Java can read in as a literal, appending the result to
     * {@code sb}. This uses 4 chars for "true" or 5 chars for "false".
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb a non-null StringBuilder (or similar) that will be modified (appended to)
     * @param value any boolean
     * @return {@code sb}, with the encoded {@code value} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public static <T extends CharSequence & Appendable> T appendReadable(T sb, boolean value) {
        try {
            sb.append(value ? "true" : "false");
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a boolean array and a delimiter to separate the items of that array, produces a String containing all
     * booleans from elements, in a way Java can read each item as a literal, separated by delimiter.
     *
     * @param delimiter the separator to put between values
     * @param elements  a boolean array; if null, this returns an empty String
     * @return a String containing all values in elements, written as "true" or "false", separated by delimiter
     */
    public static String joinReadable(CharSequence delimiter, boolean[] elements) {
        if (elements == null || elements.length == 0)
            return "";
        StringBuilder sb = new StringBuilder(elements.length * (5 + delimiter.length()));
        appendReadable(sb, elements[0]);
        for (int i = 1; i < elements.length; i++) {
            sb.append(delimiter);
            appendReadable(sb, elements[i]);
        }
        return sb.toString();
    }

    /**
     * Given a boolean array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all values from elements, in a way Java can read each item as a literal, separated by delimiter.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb        the StringBuilder (or similar) to append to; if null, this returns null
     * @param delimiter the separator to put between values
     * @param elements  a boolean array; if null, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public static <T extends CharSequence & Appendable> T appendJoinedReadable(T sb, CharSequence delimiter, boolean[] elements) {
        if (sb == null || elements == null || elements.length == 0)
            return sb;
        appendReadable(sb, elements[0]);
        try {
            for (int i = 1; i < elements.length; i++) {
                sb.append(delimiter);
                appendReadable(sb, elements[i]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Reads either "true" from source and returns true, or returns false.
     *
     * @param source a CharSequence, such as a String, containing either the text "true" to return true or anything else to return false
     * @return the boolean that source represents
     */
    public static boolean readBooleanReadable(final CharSequence source) {
        return readBooleanReadable(source, 0, source == null ? 0 : source.length());
    }

    /**
     * Reads either "true" from source and returns true, or returns false.
     *
     * @param source a CharSequence, such as a String, containing either the text "true" to return true or anything else to return false
     * @param start  the (inclusive) first character position in source to read
     * @param end    the (exclusive) last character position in source to read
     * @return the boolean that source represents
     */
    public static boolean readBooleanReadable(CharSequence source, int start, int end) {
        int len;
        if (source == null || start < 0 || end <= 4 || end - start <= 4 || (len = source.length()) - start <= 4 || end > len)
            return false;
        return source.charAt(start) == 't' && source.charAt(start + 1) == 'r'
                && source.charAt(start + 2) == 'u' && source.charAt(start + 3) == 'e';
    }
    
    /**
     * Given a String containing boolean items in Java syntax, separated by instances of delimiter, returns those values
     * as a boolean array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     *
     * @param source     a String of boolean literals (as in Java source code), separated by a delimiter, with no trailing delimiter
     * @param delimiter  the String that separates values in the source
     * @param startIndex the first index, inclusive, in source to split from
     * @param endIndex   the last index, exclusive, in source to split from
     * @return a boolean array of the values found in source
     */
    public static boolean[] booleanSplitReadable(String source, String delimiter, int startIndex, int endIndex) {
        if (source == null || delimiter == null || delimiter.isEmpty() || endIndex <= startIndex || startIndex < 0 || startIndex >= source.length())
            return new boolean[0];
        int amount = count(source, delimiter, startIndex, endIndex);
        if (amount <= 0)
            return new boolean[]{readBooleanReadable(source, startIndex, endIndex)};
        boolean[] splat = new boolean[amount + 1];
        int dl = delimiter.length()+1, idx = startIndex - dl, idx2;
        for (int i = 0; i < amount; i++) {
            splat[i] = readBooleanReadable(source, idx + dl, idx = source.indexOf('f', idx + dl));
        }
        if ((idx2 = source.indexOf('f', idx + dl)) < 0 || idx2 >= endIndex) {
            splat[amount] = readBooleanReadable(source, idx + dl, Math.min(source.length(), endIndex));
        } else {
            splat[amount] = readBooleanReadable(source, idx + dl, idx2);
        }
        return splat;
    }

    /**
     * Given a String containing boolean items in Java syntax, separated by instances of delimiter, returns those values
     * as a boolean array. If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     *
     * @param source    a String of boolean literals (as in Java source code), separated by a delimiter, with no trailing delimiter
     * @param delimiter the String that separates values in the source
     * @return a boolean array of the values found in source
     */
    public static boolean[] booleanSplitReadable(String source, String delimiter) {
        return booleanSplitReadable(source, delimiter, 0, source == null ? 0 : source.length());
    }

    /**
     * Converts the given {@code value} to a String that can be read by {@link #readBooleanPermissive(CharSequence)}.
     * This uses 1 char, either "1" for true or "0" for false.
     *
     * @param value any boolean
     * @return a new String containing {@code value} as "1" or "0"
     */
    public static String dense(boolean value) {
        return value ? "1" : "0";
    }

    /**
     * Converts the given {@code value} to a String that can be read by {@link #readBooleanPermissive(CharSequence)},
     * appending the result to {@code sb}. This uses 1 char, either "1" for true or "0" for false.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb a non-null StringBuilder (or similar) that will be modified (appended to)
     * @param value any boolean
     * @return {@code sb}, with the encoded {@code value} appended as "1" or "0"
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public static <T extends CharSequence & Appendable> T appendDense(T sb, boolean value) {
        try {
            sb.append(value ? '1' : '0');
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * Given a boolean array and a delimiter to separate the items of that array, produces a String containing all
     * booleans from elements, in a way Java can read each item as a literal, separated by delimiter.
     *
     * @param delimiter the separator to put between values
     * @param elements  a boolean array; if null, this returns an empty String
     * @return a String containing all values in elements, written as "true" or "false", separated by delimiter
     */
    public static String joinDense(CharSequence delimiter, boolean[] elements) {
        if (elements == null || elements.length == 0)
            return "";
        StringBuilder sb = new StringBuilder(elements.length * (5 + delimiter.length()));
        appendDense(sb, elements[0]);
        for (int i = 1; i < elements.length; i++) {
            sb.append(delimiter);
            appendDense(sb, elements[i]);
        }
        return sb.toString();
    }

    /**
     * Given a boolean array, a delimiter to separate the items of that array, and a StringBuilder to append to, appends to
     * the StringBuilder all values from elements, in a way Java can read each item as a literal, separated by delimiter.
     * This also accepts {@link StringBuffer}, {@link java.nio.CharBuffer}, and other CharSequence and Appendable types.
     *
     * @param sb        the StringBuilder (or similar) to append to; if null, this returns null
     * @param delimiter the separator to put between values
     * @param elements  a boolean array; if null, this returns sb without changes
     * @return {@code sb}, with {@code elements} appended
     * @param <T> any type that is both a CharSequence and an Appendable, such as StringBuilder, StringBuffer, or CharBuffer
     */
    public static <T extends CharSequence & Appendable> T appendJoinedDense(T sb, CharSequence delimiter, boolean[] elements) {
        if (sb == null || elements == null || elements.length == 0)
            return sb;
        appendDense(sb, elements[0]);
        try {
            for (int i = 1; i < elements.length; i++) {
                sb.append(delimiter);
                appendDense(sb, elements[i]);
            }
        } catch (IOException ignored) {
        }
        return sb;
    }

    /**
     * If this can read a case-insensitive "t", "y", or "1", or this can read the case-insensitive two chars "on", at
     * the start, this returns true; otherwise, it returns false. This is meant to match "t", "true", "y", "yes", "1",
     * and "on", but will also match any word starting with "t", "y", or "on".
     * This can also read the output of {@link #dense(boolean)} and {@link #appendDense(CharSequence, boolean)}.
     *
     * @param source a CharSequence, such as a String, starting with "t", "y", "1", or "on", case-insensitive, to return true
     * @return the boolean that source represents
     */
    public static boolean readBooleanPermissive(final CharSequence source) {
        return readBooleanPermissive(source, 0, source == null ? 0 : source.length());
    }

    /**
     * If this can read a case-insensitive "t", "y", or "1", or this can read the case-insensitive two chars "on", at
     * the start, this returns true; otherwise, it returns false. This is meant to match "t", "true", "y", "yes", "1",
     * and "on", but will also match any word starting with "t", "y", or "on".
     * This can also read the output of {@link #dense(boolean)} and {@link #appendDense(CharSequence, boolean)}.
     *
     * @param source a CharSequence, such as a String, starting with "t", "y", "1", or "on", case-insensitive, to return true
     * @param start  the (inclusive) first character position in source to read
     * @param end    the (exclusive) last character position in source to read
     * @return the boolean that source represents
     */
    public static boolean readBooleanPermissive(CharSequence source, int start, int end) {
        int len;
        if (source == null || start < 0 || end <= 0 || end - start <= 0 || (len = source.length()) - start <= 0 || end > len)
            return false;
        return source.charAt(start) == '1' ||
                source.charAt(start) == 't' || source.charAt(start) == 'T'
                || source.charAt(start) == 'y' || source.charAt(start) == 'Y' ||
                (end - start >= 2 &&
                        (source.charAt(start) == 'o' || source.charAt(start) == 'O') &&
                        (source.charAt(start + 1) == 'n' || source.charAt(start + 1) == 'N'));
    }

    /**
     * Given a String containing boolean items as {@link #readBooleanPermissive(CharSequence)} understands them,
     * separated by instances of delimiter, returns those values as a boolean array.
     * If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     * This is meant to match "t", "true", "y", "yes", "1",
     * and "on", but will also match any word starting with "t", "y", or "on".
     * This can also read the output of {@link #joinDense(CharSequence, boolean[])} and
     * {@link #appendJoinedDense(CharSequence, CharSequence, boolean[])}.
     *
     * @param source     a String of boolean literals (as {@link #readBooleanPermissive(CharSequence)} understands them), separated by a delimiter, with no trailing delimiter
     * @param delimiter  the String that separates values in the source
     * @param startIndex the first index, inclusive, in source to split from
     * @param endIndex   the last index, exclusive, in source to split from
     * @return a boolean array of the values found in source
     */
    public static boolean[] booleanSplitPermissive(String source, String delimiter, int startIndex, int endIndex) {
        if (source == null || delimiter == null || delimiter.isEmpty() || endIndex <= startIndex || startIndex < 0 || startIndex >= source.length())
            return new boolean[0];
        int amount = count(source, delimiter, startIndex, endIndex);
        if (amount <= 0)
            return new boolean[]{readBooleanPermissive(source, startIndex, endIndex)};
        boolean[] splat = new boolean[amount + 1];
        int dl = delimiter.length()+1, idx = startIndex - dl, idx2;
        for (int i = 0; i < amount; i++) {
            splat[i] = readBooleanPermissive(source, idx + dl, idx = source.indexOf('f', idx + dl));
        }
        if ((idx2 = source.indexOf('f', idx + dl)) < 0 || idx2 >= endIndex) {
            splat[amount] = readBooleanPermissive(source, idx + dl, Math.min(source.length(), endIndex));
        } else {
            splat[amount] = readBooleanPermissive(source, idx + dl, idx2);
        }
        return splat;
    }

    /**
     * Given a String containing boolean items as {@link #readBooleanPermissive(CharSequence)} understands them,
     * separated by instances of delimiter, returns those values as a boolean array.
     * If source or delimiter is null, or if source or delimiter is empty, this returns an empty array.
     * This is meant to match "t", "true", "y", "yes", "1",
     * and "on", but will also match any word starting with "t", "y", or "on".
     * This can also read the output of {@link #joinDense(CharSequence, boolean[])} and
     * {@link #appendJoinedDense(CharSequence, CharSequence, boolean[])}.
     *
     * @param source    a String of boolean literals (as {@link #readBooleanPermissive(CharSequence)} understands them), separated by a delimiter, with no trailing delimiter
     * @param delimiter the String that separates values in the source
     * @return a boolean array of the values found in source
     */
    public static boolean[] booleanSplitPermissive(String source, String delimiter) {
        return booleanSplitPermissive(source, delimiter, 0, source == null ? 0 : source.length());
    }

    /**
     * Scans repeatedly in {@code source} (only using the area from startIndex, inclusive, to endIndex, exclusive) for
     * the String {@code search}, not scanning the same char twice except as part of a larger String, and returns the
     * number of instances of search that were found, or 0 if source or search is null or if the searched area is empty.
     * If endIndex is negative, this will search from startIndex until the end of the source.
     * <br>
     * This is now a simple wrapper around {@link TextTools#count(String, String, int, int)}.
     *
     * @param source     a String to look through
     * @param search     a String to look for
     * @param startIndex the first index to search through, inclusive
     * @param endIndex   the last index to search through, exclusive; if negative this will search the rest of source
     * @return the number of times search was found in source
     */
    public static int count(final String source, final String search, final int startIndex, int endIndex) {
        return TextTools.count(source, search, startIndex, endIndex);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o == null || getClass() != o.getClass())
            return false;

        Base base = (Base) o;

        if (paddingChar != base.paddingChar)
            return false;
        if (positiveSign != base.positiveSign)
            return false;
        if (negativeSign != base.negativeSign)
            return false;
        if (caseInsensitive != base.caseInsensitive)
            return false;
        return Arrays.equals(toEncoded, base.toEncoded);
    }

    @Override
    public int hashCode() {
        return Hasher.barium.hash(toEncoded)
                + (caseInsensitive ? 107 * 107 * 107 : -8)
                + paddingChar * 107 * 107
                + positiveSign * 107
                + negativeSign;
    }

    @Override
    public String toString() {
        return "Base{" +
                "toEncoded=" + String.valueOf(toEncoded) +
                ", paddingChar=" + paddingChar +
                ", positiveSign=" + positiveSign +
                ", negativeSign=" + negativeSign +
                ", caseInsensitive=" + caseInsensitive +
                ", base=" + base +
                '}';
    }
}
