/*
 * Copyright (c) 2002-2026, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.captcha.modules.captchetat.web;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/**
 * A widget rendered while the CaptchEtat API failed (alert instead of the image, no sound) must be usable after a
 * successful refresh: the image element and the audio player exist in every case, hidden until there is something to
 * show, and the script shows them and hides the alert.
 */
public class CaptchEtatWidgetRecoveryTest
{
    private static final Path TEMPLATE = Path.of( "webapp/WEB-INF/templates/skin/plugins/captcha/modules/captchetat/captchetat.html" );

    private static String markup( ) throws IOException
    {
        return Files.readString( TEMPLATE, StandardCharsets.UTF_8 ).replaceFirst( "(?s)<script>.*", "" );
    }

    private static String script( ) throws IOException
    {
        return Files.readString( TEMPLATE, StandardCharsets.UTF_8 ).replaceFirst( "(?s).*<script>", "" );
    }

    @Test
    public void testImageAndAudioElementsAlwaysRendered( ) throws IOException
    {
        String strMarkup = markup( );
        assertTrue( Pattern.compile( "<#else>[\\s\\S]*captchetat_image_display[\\s\\S]*</#if>" ).matcher( strMarkup ).find( )
                || !strMarkup.contains( "<#if captchetat_image_data??>" ) , "an image element must exist when the API failed at rendering" );
        assertTrue( !Pattern.compile( "<#if captchetat_sound_data\\?\\?>\\s*<audio" ).matcher( strMarkup ).find( ),
                "the audio player must exist without sound at rendering" );
        assertTrue( strMarkup.contains( "data-captchetat-error" ), "the loading alert must be identifiable by the script" );
        assertTrue( strMarkup.contains( "data-captchetat-audio-control" ), "the audio button must be identifiable by the script" );
    }

    @Test
    public void testScriptRestoresTheWidget( ) throws IOException
    {
        String strScript = script( );
        assertTrue( strScript.contains( "imgElement.classList.replace('d-none', 'd-block')" ), "a successful refresh must show the image" );
        assertTrue( strScript.contains( "[data-captchetat-error]" ), "a successful refresh must hide the loading alert" );
        assertTrue( strScript.contains( "[data-captchetat-audio-control]" ), "the audio button must follow the sound of the refreshed captcha" );
    }
}
