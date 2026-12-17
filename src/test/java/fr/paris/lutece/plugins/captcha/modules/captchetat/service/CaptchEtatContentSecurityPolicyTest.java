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
package fr.paris.lutece.plugins.captcha.modules.captchetat.service;

import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.securityheader.ContentSecurityPolicyMerger;
import fr.paris.lutece.portal.service.securityheader.ContentSecurityPolicySource;
import fr.paris.lutece.portal.service.securityheader.ContentSecurityPolicySourceService;
import fr.paris.lutece.test.LuteceTestCase;
import jakarta.enterprise.inject.spi.CDI;

/**
 * The sound of the captcha is a data: URI: the module declares media-src data: to the Content-Security-Policy of the core (LUT-36144)
 */
public class CaptchEtatContentSecurityPolicyTest extends LuteceTestCase
{
    private static final String PLUGIN_NAME = "captchetat";
    // The default Content-Security-Policy of the pages (lutece-core 8.1.0, init_db_lutece_core.sql): no media-src
    private static final String DEFAULT_PAGE_POLICY = "default-src 'self' https://translate.googleapis.com ; script-src 'self' 'unsafe-inline' https://translate-pa.googleapis.com https://translate.googleapis.com https://translate.google.com/; style-src 'self' 'unsafe-inline' https://www.gstatic.com; img-src 'self' data: blob: https://translate.google.com/ https://translate.googleapis.com https://translate-pa.googleapis.com https://www.gstatic.com https://fonts.gstatic.com https://www.google.com ; connect-src 'self' blob: https://translate-pa.googleapis.com https://translate.googleapis.com https://translate.google.com/; object-src 'none'; font-src 'self' data:;form-action 'self'; frame-ancestors 'self'; upgrade-insecure-requests";

    private static List<ContentSecurityPolicySource> getModuleSources( )
    {
        return CDI.current( ).select( ContentSecurityPolicySourceService.class ).get( ).getDeclaredSources( ).stream( )
                .filter( source -> PLUGIN_NAME.equals( source.getPluginName( ) ) ).collect( Collectors.toList( ) );
    }

    @Test
    public void testModuleDeclaresDataMedia( )
    {
        List<ContentSecurityPolicySource> listSources = getModuleSources( );

        assertEquals( 1, listSources.size( ), "the module must declare media-src data: (the sound of the captcha is a data: URI)" );
        assertEquals( "media-src", listSources.get( 0 ).getDirective( ) );
        assertEquals( "data:", listSources.get( 0 ).getSource( ) );
        assertNull( ContentSecurityPolicyMerger.validate( "media-src", "data:" ) );
    }

    @Test
    public void testDefaultPolicyAllowsTheSound( )
    {
        String strPolicy = ContentSecurityPolicyMerger.merge( DEFAULT_PAGE_POLICY, getModuleSources( ) ).getPolicy( );

        // the directive is created from default-src, so that what default-src allows stays allowed for the media
        assertTrue( strPolicy.contains( "media-src 'self' https://translate.googleapis.com data:" ), strPolicy );
        // nothing else changes
        assertTrue( strPolicy.startsWith( "default-src 'self' https://translate.googleapis.com" ), strPolicy );
        assertEquals( 1, strPolicy.split( "media-src", -1 ).length - 1, strPolicy );
    }
}
